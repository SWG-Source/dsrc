package script.library;

import java.util.Arrays;
import java.util.Base64;
import java.util.BitSet;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Observations belong to the character. Survey identity never comes from a map pixel. */
public final class outpost_personal_survey extends outpost_personal
{
    private outpost_personal_survey() {}

    private static boolean active(obj_id epoch, Entry source)
    {
        if (!isIdValid(epoch) || source.number("epoch") != epoch.getValue()) return false;
        obj_id[] types = getResourceTypes(source.value("survey"));
        if (types != null)
            for (obj_id t : types)
                if (sameId(t, epoch))
                    return isResourceDerivedFrom(epoch, source.value("resource"));
        return false;
    }

    public static final class Observation
    {
        public final long epoch;
        public final String scene, resource;
        public final float x, z, concentration;
        public final int time;
        public final boolean historical;

        private Observation(String row, Entry source)
        {
            String[] values = row.split(":",-1);
            ensure(values.length == 6 || values.length == 7, "Survey record shape");
            resource = values.length == 7 && values[6].matches("[A-Za-z0-9 _'-]{1,96}") ? values[6] : "";
            epoch = exactLong(values[0]);
            scene = tag(values[1]);
            x = Float.parseFloat(values[2]);
            z = Float.parseFloat(values[3]);
            concentration = Float.parseFloat(values[4]);
            time = Integer.parseInt(values[5]);
            ensure(epoch > 0 && time > 0 && Float.isFinite(x) && Float.isFinite(z) &&
                Float.isFinite(concentration) && concentration >= 0, "Survey record range");
            historical = !scene.equals(source.value("world")) || !active(obj_id.getObjId(epoch), source);
        }
    }

    private static String[] log(Entry rule, obj_id actor)
    {
        String[] values = raw(actor, key(rule, "samples"));
        if (values == null) return new String[0];
        // Immutable older observations remain readable when the operator pins a new spawn.
        ensure(values[0].equals(rule.id) && values.length <= 130, "A different feature owns this survey log");
        return Arrays.copyOfRange(values, 2, values.length);
    }

    /** Called by the stock surveyComplete delivery only. Refuse a moved or reclassified observation. */
    public static Observation recordSurvey(String id, obj_id actor, obj_id spawn, String resourceName,
        String resourceClass, float measured, int time) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M155");
        Terms terms = personal(rule, actor);
        Entry source = outpost_extension.binding(rule);
        location at = getLocation(actor);
        ensure(validPoint(at) && isInWorldCell(actor) && !isSpaceScene() &&
            at.area.equals(source.value("world")) && source.value("survey").equals(resourceClass) &&
            resourceName != null && sameId(getResourceTypeByName(resourceName), spawn) && active(spawn, source) &&
            Float.isFinite(measured) && measured >= 0 && Float.compare(getResourceEfficiency(spawn, at), measured) == 0,
            "The survey must match a completed reading at the current location");
        ensure(time > 0 && time <= getCalendarTime(), "Missing survey time");
        String reading = oid(spawn) + ":" + tag(at.area) + ":" + Float.toHexString(at.x) + ":" +
            Float.toHexString(at.z) + ":" + Float.toHexString(measured) + ":" + time +
            (resourceName.matches("[A-Za-z0-9 _'-]{1,96}") ? ":" + resourceName : "");
        String[] old = log(rule, actor);
        int limit = terms.number("entries");
        if (old.length == 0 || !old[0].equals(reading))
        {
            String[] next = new String[Math.min(limit, old.length + 1)];
            next[0] = reading;
            System.arraycopy(old, 0, next, 1, next.length - 1);
            write(rule, actor, "samples", next);
        }
        return new Observation(reading, source);
    }

    public static Observation[] observations(String id, obj_id actor) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M155");
        personal(rule, actor);
        String[] fields = log(rule, actor);
        Observation[] result = new Observation[fields.length];
        Entry source = outpost_extension.binding(rule);
        for (int i = 0; i < fields.length; ++i) result[i] = new Observation(fields[i], source);
        return result;
    }

    /** Half-open rectangles in world centimetres. Coverage never comes from a client mask. */
    private static final class Chart
    {
        final String scene;
        final int x, z, size, columns, rows;
        final BitSet bits;

        Chart(String scene, int x, int z, int size, int columns, int rows, BitSet bits)
        {
            this.scene = tag(scene);
            this.x = x;
            this.z = z;
            this.size = size;
            this.columns = columns;
            this.rows = rows;
            this.bits = bits;
            ensure(Math.abs((long)x) <= 100000000L && Math.abs((long)z) <= 100000000L &&
                size > 0 && size <= 10000000 && columns >= 1 && columns <= 256 &&
                rows >= 1 && rows <= 256 && bits.length() <= columns * rows, "Invalid chart extent");
        }

        static Chart from(String[] values)
        {
            ensure(values.length >= 9 && values.length <= 32, "Incomplete chart");
            StringBuilder data = new StringBuilder();
            for (int k=8; k<values.length; k++) data.append(values[k]);
            byte[] bytes = Base64.getDecoder().decode(data.toString());
            return new Chart(values[2], Integer.parseInt(values[3]), Integer.parseInt(values[4]),
                Integer.parseInt(values[5]), Integer.parseInt(values[6]), Integer.parseInt(values[7]), BitSet.valueOf(bytes));
        }

        boolean covers(long left, long bottom, long right, long top)
        {
            if (right <= left || top <= bottom || left < x || bottom < z ||
                right > x + (long)size * columns || top > z + (long)size * rows) return false;
            int first = (int)((left - x) / size), last = (int)((right - 1 - x) / size);
            int firstRow = (int)((bottom - z) / size), lastRow = (int)((top - 1 - z) / size);
            for (int r=firstRow; r<=lastRow; ++r)
                if (bits.nextClearBit(r * columns + first) <= r * columns + last) return false;
            return true;
        }

        void save(Entry rule, obj_id actor) throws InterruptedException
        {
            // Fixed-length bit storage keeps an empty chart distinct from a missing record.
            byte[] bytes = Arrays.copyOf(bits.toByteArray(), (columns * rows + 7) / 8);
            String data = Base64.getEncoder().encodeToString(bytes);
            String[] values = new String[6 + (data.length() + 511) / 512];
            values[0] = scene;
            values[1] = Integer.toString(x);
            values[2] = Integer.toString(z);
            values[3] = Integer.toString(size);
            values[4] = Integer.toString(columns);
            values[5] = Integer.toString(rows);
            for (int i = 0; i < data.length(); i += 512)
                values[6 + i/512] = data.substring(i, Math.min(i + 512, data.length()));
            write(rule, actor, "chart", values);
        }
    }

    private static Chart current(Entry rule, obj_id actor) throws InterruptedException
    {
        Terms terms = personal(rule, actor);
        Chart chart = new Chart(terms.string("scene"), terms.number("originXCm"), terms.number("originZCm"),
            terms.number("cellCm"), terms.number("columns"), terms.number("rows"), new BitSet());
        String[] data = raw(actor, key(rule, "chart"));
        if (data == null) return chart;
        ensure(data[0].equals(rule.id), "Another feature owns this chart");
        Chart old = Chart.from(data);
        ensure(old.scene.equals(chart.scene), "Different world projections cannot share exploration credit");
        if (data[1].equals(rule.fingerprint))
        {
            ensure(chart.x == old.x && chart.z == old.z && chart.size == old.size &&
                chart.columns == old.columns && chart.rows == old.rows, "Projection changed without a new binding");
            return old;
        }
        ensure(data[1].equals(terms.string("migrateFrom")), "Review the earlier chart before migration");
        outpost_extension.approvedMigration(rule, data[1]);
        for (int r=0; r<chart.rows; r++)
            for (int c=0; c<chart.columns; c++)
            {
                long left = chart.x + (long)c * chart.size, bottom = chart.z + (long)r * chart.size;
                if (old.covers(left, bottom, left + chart.size, bottom + chart.size))
                    chart.bits.set(r * chart.columns + c);
            }
        chart.save(rule, actor);
        return chart;
    }

    /** An eligible live visit reveals the cell containing the actual actor, never a requested waypoint. */
    public static boolean surveySquare(String id, obj_id actor) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M490");
        Chart chart = current(rule, actor);
        location point = getLocation(actor);
        ensure(validPoint(point) && chart.scene.equals(point.area) && isInWorldCell(actor) && !isSpaceScene(),
            "Leave the interior and visit the active survey area");
        double dx = Math.floor(point.x * 100.0) - chart.x, dz = Math.floor(point.z * 100.0) - chart.z;
        if (dx < 0 || dz < 0 || dx >= chart.columns * (double)chart.size || dz >= chart.rows * (double)chart.size)
            return false;
        int bit = (int)(dz/chart.size) * chart.columns + (int)(dx/chart.size);
        if (chart.bits.get(bit)) return false;
        chart.bits.set(bit);
        chart.save(rule, actor);
        return true;
    }

    /** The renderer must use this same coverage rule for every zoom and label. */
    public static boolean revealed(String id, obj_id actor, String scene, long leftCm, long bottomCm, long rightCm, long topCm)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M490");
        Chart chart = current(rule, actor);
        return chart.scene.equals(scene) && chart.covers(leftCm, bottomCm, rightCm, topCm);
    }

/** A four-way view. Only fully covered children expose coordinates, even at the widest zoom. */
    public static final class Window
    {
        public final String scene;
        public final int surveyed, total;
        public final String[] labels, paths;

        private Window(Chart chart, String path)
        {
            scene = chart.scene;
            surveyed = chart.bits.cardinality();
            total = chart.rows * chart.columns;
            ensure(path != null && path.matches("[0-3]{0,8}"), "Invalid chart scale");
            int c = 0, r = 0, width = chart.columns, height = chart.rows;
            for (int n=0; n<path.length(); ++n)
            {
                ensure(width > 1 || height > 1, "Already at the finest scale");
                int q = path.charAt(n) - '0', left = (width + 1)/2, bottom = (height + 1)/2;
                if ((q & 1) != 0) { c += left; width -= left; }
                else width = left;
                if ((q & 2) != 0) { r += bottom; height -= bottom; }
                else height = bottom;
                ensure(width > 0 && height > 0, "Outside the recorded chart");
            }
            boolean split = width > 1 || height > 1;
            java.util.List<String> choices = new java.util.ArrayList<>();
            java.util.List<String> zooms = new java.util.ArrayList<>();
            int left = (width + 1)/2, bottom = (height + 1)/2;
            for (int q : new int[]{2,3,0,1})
            {
                boolean east = (q & 1) != 0, north = (q & 2) != 0;
                int w = east ? width - left : left, h = north ? height - bottom : bottom;
                if (w == 0 || h == 0) continue;
                long x = chart.x + (long)(c + (east ? left : 0)) * chart.size;
                long z = chart.z + (long)(r + (north ? bottom : 0)) * chart.size;
                long endX = x + (long)w * chart.size, endZ = z + (long)h * chart.size;
                String direction = (height > 1 ? (north ? "North" : "South") : "") +
                    (width > 1 && height > 1 ? "-" : "") + (width > 1 ? (east ? "East" : "West") : "");
                String name = split ? direction + "   " : "";
                if (chart.covers(x,z,endX,endZ))
                    name += "Surveyed   " + meters(x) + ", " + meters(z) + " to " + meters(endX) + ", " + meters(endZ);
                else name += "Uncharted";
                choices.add(name);
                zooms.add(split ? path + q : "");
            }
            if (!path.isEmpty())
            {
                choices.add("Zoom out");
                zooms.add(path.substring(0,path.length()-1));
            }
            labels = choices.toArray(new String[0]);
            paths = zooms.toArray(new String[0]);
        }

        private String meters(long cm)
        {
            return java.math.BigDecimal.valueOf(cm,2).stripTrailingZeros().toPlainString();
        }
    }

    public static Window surveyWindow(String id, obj_id actor, String path) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M490");
        return new Window(current(rule,actor),path);
    }
}
