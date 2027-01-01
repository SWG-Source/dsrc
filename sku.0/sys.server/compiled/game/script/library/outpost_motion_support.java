package script.library;

import java.util.Arrays;
import script.location;
import script.obj_id;
import script.vector;
import script.library.outpost_release.Entry;

/** Shared, package-private guards. A host is the one authoritative script
 * owner, never an object selected by an incoming client request. */
abstract class outpost_motion_support extends script.base_script
{
    // Stock obj_id.packAllScriptVars replicates snapshots to proxy servers.
    // A different process has a different local frame clock.
    private static final String PHYSICS_INSTANCE = java.util.UUID.randomUUID().toString();

    static void ensure(boolean ok, String why)
    {
        if (!ok)
            throw new IllegalArgumentException(why);
    }

    static boolean localObject(obj_id object)
    {
        return isIdValid(object) && object.isLoaded() && object.isAuthoritative()
            && !object.isBeingDestroyed() && exists(object);
    }

    static boolean present(obj_id object)
    {
        return localObject(object) && isInWorld(object);
    }

    static boolean person(obj_id object)
    {
        return present(object) && outpost_systems.playerHere(object);
    }

    static boolean hull(obj_id ship)
    {
        return present(ship) && space_utils.isShip(ship) && getShipCurrentChassisHitPoints(ship) > 0;
    }

    static boolean sameId(obj_id a, obj_id b)
    {
        return isIdValid(a) && a.equals(b);
    }

    // Receipts can outlive the ship or probe. This comparison establishes
    // historical identity only. Physical actions still require a live object.
    static boolean receiptId(obj_id a, obj_id b)
    {
        return a != null && b != null && a.getValue() > 0 && a.getValue() == b.getValue();
    }

    static String objectKey(obj_id value)
    {
        ensure(isIdValid(value) && value.getValue() > 0, "A positive server object ID is required");
        return Long.toString(value.getValue());
    }

    static obj_id object(String key)
    {
        long value = Long.parseLong(key);
        ensure(value > 0, "Invalid stored object ID");
        return obj_id.getObjId(value);
    }

    static String[] parts(String row, String delimiter, int count)
    {
        String[] fields = row.split(delimiter, -1);
        ensure(fields.length == count, "Incomplete motion record");
        for (String value : fields)
            ensure(!value.isEmpty(), "Empty motion field");
        return fields;
    }

    static long instant()
    {
        long now = System.currentTimeMillis();
        ensure(now > 0, "Server clock unavailable");
        return now;
    }

    static boolean finite(location p)
    {
        return p != null && Float.isFinite(p.x) && Float.isFinite(p.y) && Float.isFinite(p.z)
            && getCurrentSceneName().equals(p.area);
    }

    static boolean outside(location p)
    {
        return finite(p) && !isIdValid(p.cell);
    }

    static boolean usable(vector v)
    {
        return v != null && Float.isFinite(v.x) && Float.isFinite(v.y) && Float.isFinite(v.z);
    }

    static vector vec(double x, double y, double z)
    {
        vector v = new vector((float)x, (float)y, (float)z);
        ensure(usable(v), "Motion exceeds native precision");
        return v;
    }

    static vector pos(location point)
    {
        ensure(outside(point), "Expected an exterior position in the active scene");
        return vec(point.x, point.y, point.z);
    }

    static location point(vector v)
    {
        ensure(usable(v), "Invalid motion vector");
        return new location(v.x, v.y, v.z, getCurrentSceneName());
    }

    static vector delta(vector a, vector b)
    {
        return vec((double)a.x - b.x, (double)a.y - b.y, (double)a.z - b.z);
    }

    static vector advance(vector from, vector rate, double seconds)
    {
        return vec(from.x + rate.x * seconds, from.y + rate.y * seconds, from.z + rate.z * seconds);
    }

    static double dot(vector a, vector b)
    {
        return (double)a.x * b.x + (double)a.y * b.y + (double)a.z * b.z;
    }

    static double length(vector v)
    {
        return Math.sqrt(dot(v, v));
    }

    // First nonnegative root of a*t^2 + 2*b*t + c = 0. Using the
    // complementary root avoids cancellation near an immediate contact.
    static double firstRoot(double a, double b, double c)
    {
        ensure(Double.isFinite(a) && Double.isFinite(b) && Double.isFinite(c), "Invalid motion coefficients");
        if (c <= 0)
            return 0;
        if (a == 0)
            return b < 0 ? -c / (2.0 * b) : Double.POSITIVE_INFINITY;
        double d = b * b - a * c;
        if (d < 0)
            return Double.POSITIVE_INFINITY;
        double q = -b - Math.copySign(Math.sqrt(d), b);
        if (q == 0)
            return Double.POSITIVE_INFINITY;
        double one = q / a, two = c / q;
        return Math.min(one >= 0 ? one : Double.POSITIVE_INFINITY,
            two >= 0 ? two : Double.POSITIVE_INFINITY);
    }

    static double firstTouch(vector separation, vector relativeVelocity, double radius)
    {
        ensure(Double.isFinite(radius) && radius > 0, "Invalid swept radius");
        return firstRoot(dot(relativeVelocity, relativeVelocity), dot(separation, relativeVelocity),
            dot(separation, separation) - radius * radius);
    }

    static double radius(obj_id body)
    {
        double r = getObjectCollisionRadius(body);
        ensure(Double.isFinite(r) && r > 0, "Collision envelope unavailable");
        return r;
    }

    static vector unit(vector v)
    {
        ensure(usable(v) && length(v) > 0, "Direction unavailable");
        double scale = 1.0 / length(v);
        return vec(v.x * scale, v.y * scale, v.z * scale);
    }

    static boolean near(location a, location b, double limit)
    {
        if (!finite(a) || !finite(b) || !outpost_systems.sameFrame(a, b))
            return false;
        double x = (double)a.x - b.x, y = (double)a.y - b.y, z = (double)a.z - b.z;
        return x*x + y*y + z*z <= limit * limit;
    }

    static String pack(vector v)
    {
        ensure(usable(v), "Cannot record a non-finite vector");
        return v.x + "," + v.y + "," + v.z;
    }

    static vector unpack(String stored)
    {
        String[] v = parts(stored, ",", 3);
        return vec(Double.parseDouble(v[0]), Double.parseDouble(v[1]), Double.parseDouble(v[2]));
    }

    static boolean sight(obj_id observer, obj_id enemy)
    {
        if (!hull(observer) || !hull(enemy) || observer.equals(enemy) || !canSee(observer, enemy))
            return false;
        obj_id[] contacts = getObservedEnemyShips(observer);
        return contacts != null && Arrays.asList(contacts).contains(enemy);
    }

    static int weapon(obj_id ship, int index)
    {
        ensure(hull(ship) && index >= 0 && index <= 99, "Weapon station unavailable");
        int slot = ship_chassis_slot_type.SCST_weapon_0 + index;
        ensure(isShipSlotInstalled(ship, slot) && !isShipComponentDisabled(ship, slot)
            && !isShipComponentLowPower(ship, slot)
            && (getShipComponentFlags(ship, slot) & ship_component_flags.SCF_demolished) == 0, "Weapon offline");
        int crc = getShipComponentCrc(ship, slot);
        ensure(crc != 0, "Weapon descriptor unavailable");
        return crc;
    }

    static final class Profile
    {
        final Entry feature, binding;
        final obj_id host;
        final String key;
        private final String[] values;
        private boolean vehicleInstance;

        Profile(Entry rule, obj_id owner, String... names) throws InterruptedException
        {
            outpost_extension.authorize(rule, owner);
            feature = rule;
            host = owner;
            binding = outpost_extension.binding(rule);
            ensure(binding.capability.equals(rule.value("owner")) && localObject(owner)
                && sameId(owner, getSelf()), "Use the signed motion owner on its own authority");
            key = "outpost.extensions." + rule.value("scope") + ".motion";
            String[] lines = outpost_extension.configurationText(rule).split("\n", -1);
            ensure(lines.length == names.length + 3 && lines[0].equals("feature=" + rule.value("feature"))
                && lines[1].equals("scene=" + getCurrentSceneName()) && lines[lines.length - 1].isEmpty(),
                "Wrong scene or motion configuration");
            values = new String[names.length];
            for (int i = 0; i < names.length; ++i)
            {
                String[] pair = parts(lines[i + 2], "=", 2);
                ensure(names[i].equals(pair[0]), "Expected " + names[i]);
                values[i] = pair[1];
            }
        }

        String term(int index)
        {
            return values[index];
        }

        int number(int index)
        {
            return Integer.parseInt(values[index]);
        }

        double metres(int index)
        {
            return number(index) / 100.0;
        }

        void vehicleBinding() throws InterruptedException
        {
            ensure("galaxy.vehicle/1".equals(binding.capability) && !isSpaceScene() && present(host)
                && binding.value("vehicle").equals(getTemplateName(host)) && vehicle.isVehicle(host),
                "Vehicle does not match the signed template");
            vehicleInstance = true;
        }

        void shipBinding()
        {
            // The signed binding may supply just the approved family data.
            // Always compare the live ship to the actual binding's fields.
            ensure("galaxy.ship/1".equals(outpost_extension.family(feature)) && isSpaceScene() && hull(host)
                && binding.value("shipTemplate").equals(getTemplateName(host))
                && binding.value("chassisKey").equals(getShipChassisType(host)),
                "Ship does not match the signed chassis");
        }

        long lifetime()
        {
            ensure("galaxy.trajectory/1".equals(outpost_extension.family(feature)) && isSpaceScene(),
                "Expected a space trajectory binding");
            int duration = binding.integer("lifetime");
            ensure(duration > 0, "Expected a positive trajectory lifetime in milliseconds");
            return duration;
        }

        String[] read(int count)
        {
            // Stock vehicles are created afresh from a datapad. Keep their
            // occupants and shoreline state for this physical object's life.
            // Heat belongs to the persistent device and never uses this path.
            String[] rows;
            if (vehicleInstance && !isObjectPersisted(host))
            {
                if (!hasObjVar(host, key))
                    return null;
                String[] value = getStringArrayObjVar(host, key);
                ensure(value != null && value.length >= 5 && feature.id.equals(value[0])
                    && feature.fingerprint.equals(value[1]), "Vehicle record needs reconciliation");
                rows = Arrays.copyOfRange(value, 2, value.length);
                for (String row : rows)
                    ensure(row != null && !row.isEmpty(), "Incomplete vehicle record");
            }
            else
                rows = outpost_systems.read(host, key, feature);
            if (rows.length == 0)
                return null;
            ensure(rows.length >= 3 && rows[0].equals(binding.fingerprint)
                && rows[1].equals(feature.value("revision")) && rows[2].equals(objectKey(host))
                && (count < 0 || rows.length == count + 3), "Motion state needs owner reconciliation");
            return Arrays.copyOfRange(rows, 3, rows.length);
        }

        void save(String... body)
        {
            String[] rows = new String[3 + body.length];
            rows[0] = binding.fingerprint;
            rows[1] = feature.value("revision");
            rows[2] = objectKey(host);
            System.arraycopy(body, 0, rows, 3, body.length);
            if (vehicleInstance && !isObjectPersisted(host))
            {
                String[] value = new String[rows.length + 2];
                value[0] = feature.id;
                value[1] = feature.fingerprint;
                System.arraycopy(rows, 0, value, 2, rows.length);
                ensure(setObjVar(host, key, value), "Vehicle record write rejected");
            }
            else
                outpost_systems.save(host, key, feature, rows);
            if (!Arrays.equals(body, read(body.length)))
                throw new IllegalStateException("Could not confirm motion record");
        }

        // Physics samples belong to one live authority. On migration they
        // start with zero elapsed time. Never store entitlements this way.
        String[] samples(int count) throws InterruptedException
        {
            if (!utils.hasScriptVar(host, key))
                return null;
            String[] row = utils.getStringArrayScriptVar(host, key);
            ensure(row != null && (row.length == count + 4 || row.length == count + 5) && feature.id.equals(row[0])
                && feature.fingerprint.equals(row[1]) && binding.fingerprint.equals(row[2])
                && objectKey(host).equals(row[3]), "Physics snapshot belongs to a different owner or release");
            // Pre-upgrade snapshots lack an instance marker. Neither
            // those nor proxy copies may grant a fresh movement budget.
            if (row.length == count + 4 || !PHYSICS_INSTANCE.equals(row[4]))
                return null;
            return Arrays.copyOfRange(row, 5, row.length);
        }

        void sample(String... body) throws InterruptedException
        {
            String[] row = new String[5 + body.length];
            row[0] = feature.id;
            row[1] = feature.fingerprint;
            row[2] = binding.fingerprint;
            row[3] = objectKey(host);
            row[4] = PHYSICS_INSTANCE;
            System.arraycopy(body, 0, row, 5, body.length);
            ensure(utils.setScriptVar(host, key, row) && Arrays.equals(body, samples(body.length)),
                "Cannot save motion snapshot");
        }
    }
}
