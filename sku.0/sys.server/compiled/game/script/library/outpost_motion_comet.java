package script.library;

import java.util.Arrays;
import java.util.HashSet;
import script.location;
import script.obj_id;
import script.transform;
import script.vector;
import script.library.outpost_release.Entry;

/** M494. Store scientific observations on the persistent event owner.
 * The stock city admission ledger, pilot inventory and rewards are separate. */
public final class outpost_motion_comet extends outpost_motion_support
{
    private outpost_motion_comet() {}

    public static final class Survey
    {
        public final String key;
        public final obj_id researcher, probe, marker;
        public final long attachedAtMs;
        public final vector cometLocal, worldAtAttachment;
        public final boolean settled;

        private Survey(Profile p, String[] record, boolean complete)
        {
            key = p.feature.id + "/" + p.feature.fingerprint + "/" + record[1];
            researcher = object(record[0]);
            probe = object(record[1]);
            marker = object(record[2]);
            attachedAtMs = Long.parseLong(record[3]);
            cometLocal = unpack(record[4]);
            worldAtAttachment = unpack(record[5]);
            settled = complete;
        }
    }

    private static Profile event(Entry rule, obj_id comet) throws InterruptedException
    {
        Profile p = new Profile(rule, comet, "probe", "marker", "deployCm", "departure");
        ensure(isSpaceScene() && "galaxy.event/1".equals(p.binding.capability)
            && p.binding.number("objects") == comet.getValue()
            && p.number(3) * 1000L > outpost_systems.window(p.binding)[1]
            && "visit".equals(p.binding.value("permissions")), "Invalid survey owner or departure");
        return p;
    }

    private static String[] records(Profile p)
    {
        String[] rows = p.read(-1);
        if (rows == null)
            return new String[] { "open" };
        ensure(rows.length >= 1 && rows.length - 1 <= p.binding.integer("capacity")
            && ("open".equals(rows[0]) || "settled".equals(rows[0])), "Review the survey admission count");
        HashSet<String> people = new HashSet<String>(), items = new HashSet<String>(), markers = new HashSet<String>();
        for (int i = 1; i < rows.length; ++i)
        {
            String[] fields = parts(rows[i], "/", 6);
            Survey sample = new Survey(p, fields, false);
            ensure(people.add(fields[0]) && items.add(fields[1]) && markers.add(fields[2])
                && outpost_systems.open(p.binding, sample.attachedAtMs), "Conflicting or late survey record");
        }
        return rows;
    }

    private static void eligible(Profile p, String[] rows, obj_id pilot, obj_id probe) throws InterruptedException
    {
        ensure("open".equals(rows[0]) && outpost_systems.open(p.binding, instant())
            && rows.length - 1 < p.binding.integer("capacity"), "Admission closed or full. Keep the probe");
        ensure(person(pilot) && present(p.host) && outside(getLocation(p.host)) && !isMob(p.host)
            && outpost_systems.atRegion(p.host, p.binding.list("venue")), "Comet outside its approved survey venue");
        int sponsor = p.binding.integer("sponsor");
        ensure(cityExists(sponsor) && !city.isCityBanned(pilot, sponsor), "Survey sponsor unavailable");
        outpost_items_support.directInventory(pilot, probe);
        ensure(p.term(0).equals(getTemplateName(probe)), "Wrong survey probe template");
        obj_id ship = getPilotedShip(pilot);
        ensure(hull(ship) && sameId(getShipPilot(ship), pilot) && canSee(ship, p.host)
            && near(getLocation(ship), getLocation(p.host), p.metres(2)), "Pilot a ship within deployment range");
        for (int i = 1; i < rows.length; ++i)
        {
            String[] row = parts(rows[i], "/", 6);
            ensure(!sameId(pilot, object(row[0])) && !sameId(probe, object(row[1])),
                "Survey already reserved for this pilot or probe");
        }
    }

    /** Preflight is advisory only. Do not consume a probe here. */
    public static boolean mayLaunch(String id, obj_id comet, obj_id pilot, obj_id probe) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M494");
        Profile p = event(entry, comet);
        eligible(p, records(p), pilot, probe);
        return true;
    }

    private static void marker(Profile p, obj_id physical, obj_id pilot, obj_id probe)
    {
        String root = "outpost.extensions." + p.feature.value("scope");
        ensure(present(physical) && !sameId(physical, p.host) && !sameId(physical, probe)
            && !isMob(physical) && !space_utils.isShip(physical) && outside(getLocation(physical))
            && !isIdValid(getContainedBy(physical)) && getObjectCollisionRadius(physical) == 0
            && p.term(1).equals(getTemplateName(physical)) && p.feature.id.equals(getStringObjVar(physical, root + ".entry"))
            && p.feature.fingerprint.equals(getStringObjVar(physical, root + ".pin"))
            && receiptId(pilot, getObjIdObjVar(physical, root + ".pilot"))
            && receiptId(probe, getObjIdObjVar(physical, root + ".probe")),
            "Unverified survey marker or launch identity");
    }

    /** Only the native-contact owner calls this on confirmed attachment.
     * Record the impact in both frames before admitting it as research. */
    public static Survey attach(String id, obj_id comet, obj_id pilot, obj_id probe, obj_id physical)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M494");
        Profile p = event(entry, comet);
        String[] rows = records(p);
        eligible(p, rows, pilot, probe);
        marker(p, physical, pilot, probe);
        for (int i = 1; i < rows.length; ++i)
            ensure(!sameId(physical, object(parts(rows[i], "/", 6)[2])), "Survey marker already attached");
        int frame = getServerFrame();
        transform body = getTransform_o2w(comet);
        ensure(body != null && near(getLocation(physical), getLocation(comet), radius(comet)),
            "No confirmed contact with the comet");
        vector world = pos(getLocation(physical));
        vector local = body.rotateTranslate_p2l(world);
        long now = instant();
        ensure(getServerFrame() == frame && outpost_systems.open(p.binding, now), "Attachment too late. Keep the probe");
        String[] values = { objectKey(pilot), objectKey(probe), objectKey(physical),
            Long.toString(now), pack(local), pack(world) };
        String[] next = Arrays.copyOf(rows, rows.length + 1);
        next[rows.length] = String.join("/", values);
        p.save(next);
        return new Survey(p, values, false);
    }

    /** Move only the exact launch marker. The pilot's item never moves. */
    public static location follow(String id, obj_id comet, obj_id physical) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M494");
        Profile p = event(entry, comet);
        String[] rows = records(p);
        ensure(present(comet) && outside(getLocation(comet)), "Comet unavailable. Retain its records");
        for (int i = 1; i < rows.length; ++i)
        {
            Survey sample = new Survey(p, parts(rows[i], "/", 6), "settled".equals(rows[0]));
            if (!sameId(sample.marker, physical))
                continue;
            marker(p, physical, sample.researcher, sample.probe);
            transform body = getTransform_o2w(comet);
            ensure(body != null, "Wait for the comet transform");
            location next = point(body.rotateTranslate_l2p(sample.cometLocal));
            if (!near(getLocation(physical), next, 0))
                ensure(setLocation(physical, next) && near(getLocation(physical), next, 0),
                    "Marker movement unconfirmed. Resample the comet");
            return next;
        }
        throw new IllegalArgumentException("No attachment for this marker");
    }

    /** Seal the whole occurrence atomically, including offline pilots. Each
     * stored measurement is its own immutable result. No award side effect. */
    public static Survey[] settle(String id, obj_id comet) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M494");
        Profile p = event(entry, comet);
        ensure(instant() >= outpost_systems.window(p.binding)[1], "Finish the admission window first");
        String[] rows = records(p);
        if ("open".equals(rows[0]))
        {
            rows[0] = "settled";
            p.save(rows);
        }
        Survey[] results = new Survey[rows.length - 1];
        for (int i = 0; i < results.length; ++i)
            results[i] = new Survey(p, parts(rows[i + 1], "/", 6), true);
        return results;
    }

    /** Read-only retrieval, including after reconnect. Never issues a grant. */
    public static Survey result(String id, obj_id comet, obj_id pilot) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M494");
        Profile p = event(entry, comet);
        ensure(person(pilot), "Use the connected original researcher");
        String[] rows = records(p);
        for (int i = 1; i < rows.length; ++i)
        {
            String[] fields = parts(rows[i], "/", 6);
            if (sameId(pilot, object(fields[0])))
                return new Survey(p, fields, "settled".equals(rows[0]));
        }
        return null;
    }

    /** Only a navigation marker can retire. Keep the event owner and
     * results available even when the comet has left the visible scene. */
    public static boolean mayRetire(String id, obj_id comet, obj_id physical) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M494");
        Profile p = event(entry, comet);
        String[] rows = records(p);
        if (instant() < p.number(3) * 1000L || !"settled".equals(rows[0]))
            return false;
        for (int i = 1; i < rows.length; ++i)
        {
            String[] fields = parts(rows[i], "/", 6);
            if (sameId(physical, object(fields[2])))
            {
                marker(p, physical, object(fields[0]), object(fields[1]));
                return true;
            }
        }
        return false;
    }
}
