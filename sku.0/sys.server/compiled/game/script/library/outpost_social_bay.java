package script.library;

import java.util.UUID;
import script.dictionary;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** M214. Occupancy and actual arrival are different facts. Only the registered terminal releases a booking. */
public final class outpost_social_bay extends outpost_social
{
    private outpost_social_bay() {}

    private static final String WITNESS = "outpost.systems.launch_witness";
    private static final String GUARD = "outpost.social.bay.guard";
    private static final String ROUTE = "outpost.social.bay.entry";
    private static final String FLIGHT = "outpost.social.flight";

    private static Book bay(Entry e, obj_id terminal, String reservation) throws InterruptedException
    {
        Book b = new Book(e, terminal, "destination");
        Entry service = outpost_extension.binding(e);
        check(service.id.equals(reservation) && service.id.equals(getStringObjVar(terminal, "outpost.systems.civicId"))
            && service.fingerprint.equals(getStringObjVar(terminal, "outpost.systems.civicPin"))
            && hasScript(terminal, "outpost.systems.reserved_launch") && hasScript(terminal, "outpost.systems.civic_terminal")
            && e.id.equals(getStringObjVar(terminal, ROUTE))
            && (!hasObjVar(terminal, GUARD) || e.id.equals(getStringObjVar(terminal, GUARD))),
            "Incomplete launch reservation policy");
        return b;
    }

    public static boolean dispatchBay(String id, obj_id terminal, String reservation, obj_id pilot, obj_id ship,
        String destination, long serial) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M214");
        Book b = bay(e, terminal, reservation);
        if (serial <= 0 || b.has("serial") || hasObjVar(terminal, GUARD) || !b.setting("destination").equals(destination)
            || !live(ship) || !ship.isAuthoritative() || ship.isBeingDestroyed() || !isObjectPersisted(ship)
            || !space_utils.isShip(ship)
            || !pilot.equals(getOwner(ship)) || !stowed(pilot, ship)
            || outpost_systems_civic.occupiedSerial(reservation, terminal, pilot) != serial) return false;

        // A notice may be retried even after other pilots have passed through this bay.
        String previous = "notice/" + identity(ship);
        if (hasObjVar(ship, FLIGHT) || hasScript(ship, WITNESS))
        {
            String[] prior = hasObjVar(ship, FLIGHT) ? getStringArrayObjVar(ship, FLIGHT) : null;
            if (prior == null || prior.length != 9 || !"arrived".equals(prior[8]) || !e.id.equals(prior[0])
                || !e.fingerprint.equals(prior[1]) || !identity(terminal).equals(prior[2])
                || !identity(pilot).equals(prior[4]) || !identity(ship).equals(prior[5])
                || !b.matches(previous, noticeDigest(prior))) return false;
            drop(ship);
            if (hasObjVar(ship, FLIGHT) || hasScript(ship, WITNESS)) return false;
        }
        b.rows.remove(previous);

        // A server-only, single-use challenge binds this precise ship to this precise dispatch.
        String challenge = UUID.randomUUID().toString();
        b.put("pilot", pilot);
        b.put("ship", ship);
        b.put("serial", serial);
        b.put("proof", challenge);
        b.put("phase", "armed");
        check(setObjVar(terminal, GUARD, id), "Cannot protect the occupied slot");
        b.commit();
        String[] record = { e.id, e.fingerprint, identity(terminal), Long.toString(serial), identity(pilot),
            identity(ship), destination, challenge, "preparing" };
        if (!setObjVar(ship, FLIGHT, record) || attachScript(ship, WITNESS) != SCRIPT_CONTINUE || !hasScript(ship, WITNESS))
            return false;
        if (!outpost_systems_civic.dispatchOnce(reservation, terminal, pilot, serial)) return false;
        record[8] = "leaving";
        return setObjVar(ship, FLIGHT, record);
    }

    private static boolean stowed(obj_id pilot, obj_id ship) throws InterruptedException
    {
        if (!playerHere(pilot) || !live(ship) || !ship.isAuthoritative() || !pilot.equals(getOwner(ship))
            || isInSecureTrade(ship)) return false;
        obj_id device = getContainedBy(ship);
        if (!live(device) || !device.isAuthoritative() || isInSecureTrade(device)
            || getGameObjectType(device) != GOT_data_ship_control_device || !utils.isNestedWithin(device, pilot))
            return false;
        obj_id[] cargo = getContents(device);
        return cargo != null && cargo.length == 1 && ship.equals(cargo[0])
            && ship.equals(space_transition.getShipFromShipControlDevice(device));
    }

    private static dictionary receipt(String[] r)
    {
        dictionary data = new dictionary();
        data.put("entry", r[0]);
        data.put("pin", r[1]);
        data.put("bay", r[2]);
        data.put("serial", r[3]);
        data.put("pilot", r[4]);
        data.put("ship", r[5]);
        data.put("area", r[6]);
        data.put("challenge", r[7]);
        return data;
    }

    private static final String[] FIELDS = { "entry", "pin", "bay", "serial", "pilot", "ship", "area", "challenge" };

    private static boolean matches(dictionary data, String[] expected)
    {
        if (data == null) return false;
        for (int i = 0; i < FIELDS.length; ++i)
            if (expected[i] == null || !expected[i].equals(data.getString(FIELDS[i]))) return false;
        return true;
    }

    private static String noticeDigest(String[] row)
    {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < FIELDS.length; ++i)
        {
            check(row[i] != null && !row[i].isEmpty(), "Incomplete launch receipt");
            body.append(row[i].length()).append(':').append(row[i]);
        }
        return hash(body.toString());
    }

    private static String[] outstanding(Book b, dictionary data)
    {
        if (data == null || !b.has("notice/" + data.getString("ship"))) return null;
        String[] row = new String[FIELDS.length];
        for (int i = 0; i < row.length; ++i)
        {
            row[i] = data.getString(FIELDS[i]);
            if (row[i] == null) return null;
        }
        return b.rule.id.equals(row[0]) && b.rule.fingerprint.equals(row[1]) && identity(b.host).equals(row[2])
            && b.matches("notice/" + row[5], noticeDigest(row)) ? row : null;
    }

    /** Authority travels with this exact enrolled ship. No supplied message identifies its location. */
    public static boolean reportArrival(String id, obj_id ship) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M214");
        if (!runsOn(ship) || !ship.isAuthoritative() || ship.isBeingDestroyed() || !hasScript(ship, WITNESS)
            || !hasObjVar(ship, FLIGHT)) return false;
        String[] r = getStringArrayObjVar(ship, FLIGHT);
        if (r == null || r.length != 9 || !e.id.equals(r[0]) || !e.fingerprint.equals(r[1])
            || !identity(ship).equals(r[5]) || !space_utils.isShip(ship)) return false;
        if ("leaving".equals(r[8]))
        {
            location here = getLocation(ship);
            if (!isSpaceScene() || !isInWorld(ship) || here == null || !r[6].equals(here.area)
                || !r[6].equals(getCurrentSceneName()) || !Float.isFinite(here.x)
                || !Float.isFinite(here.y) || !Float.isFinite(here.z)
                || !object(r[4]).equals(getOwner(ship))) return false;
            r[8] = "arrived";
            if (!setObjVar(ship, FLIGHT, r)) return false;
        }
        return "arrived".equals(r[8]) && messageTo(object(r[2]), "outpostShipArrival", receipt(r), 0.0f, true);
    }

    private static String[] expected(Book b)
    {
        return new String[]{ b.rule.id, b.rule.fingerprint, identity(b.host), b.get("serial"),
            b.get("pilot"), b.get("ship"), b.setting("destination"), b.get("proof") };
    }

    private static void drop(obj_id ship)
    {
        removeObjVar(ship, FLIGHT);
        if (!hasObjVar(ship, FLIGHT) && hasScript(ship, WITNESS)) detachScript(ship, WITNESS);
    }

    public static void acknowledgeShip(String id, obj_id ship, dictionary data) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M214");
        if (!runsOn(ship) || !ship.isAuthoritative() || !hasObjVar(ship, FLIGHT)) return;
        String[] r = getStringArrayObjVar(ship, FLIGHT);
        if (r != null && r.length == 9 && "arrived".equals(r[8]) && e.id.equals(r[0])
            && e.fingerprint.equals(r[1]) && identity(ship).equals(r[5]) && matches(data, r))
        {
            removeObjVar(ship, FLIGHT);
            if (hasObjVar(ship, FLIGHT)) return;
            messageTo(object(r[2]), "outpostShipWitnessClosed", receipt(r), 0.0f, true);
            if (hasScript(ship, WITNESS)) detachScript(ship, WITNESS);
        }
    }

    /** A cleanup confirmation may only discard its own notice. It never releases an occupied slot. */
    public static boolean retireNotice(String id, obj_id terminal, String reservation, dictionary data)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M214");
        Book b = bay(e, terminal, reservation);
        String[] row = outstanding(b, data);
        if (row == null) return false;
        b.rows.remove("notice/" + row[5]);
        b.commit();
        return true;
    }

    private static boolean release(Book b, String reservation) throws InterruptedException
    {
        if (!b.matches("phase", "arrived") && !b.matches("phase", "stowed")) return false;
        // Native clear verifies the exact occupied serial and re-reads every object in the physical volume.
        if (!outpost_systems_civic.clear(reservation, b.host, b.num("serial"))) return false;
        // The terminal may be reused before a delayed ship ever receives its acknowledgement.
        b.rows.keySet().removeIf(key -> !key.startsWith("notice/"));
        b.commit();
        removeObjVar(b.host, GUARD);
        return true;
    }

    public static boolean receiveArrival(String id, obj_id terminal, String reservation, dictionary data)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M214");
        Book b = bay(e, terminal, reservation);
        if (!b.has("serial") || !hasObjVar(terminal, GUARD) || !matches(data, expected(b)))
        {
            String[] prior = outstanding(b, data);
            return prior != null && messageTo(object(prior[5]), "outpostShipSettled", receipt(prior), 0.0f, true);
        }
        if (b.matches("phase", "armed"))
        {
            b.put("phase", "arrived");
            b.put("notice/" + b.get("ship"), noticeDigest(expected(b)));
            b.commit();
            b = bay(e, terminal, reservation);
        }
        if (!b.matches("phase", "arrived")) return false;
        messageTo(b.who("ship"), "outpostShipSettled", receipt(expected(b)), 0.0f, true);
        return release(b, reservation);
    }

    /** Leaving the trigger is never, by itself, an arrival receipt. */
    public static boolean leaveBay(String id, obj_id terminal, String reservation, obj_id actor)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M214");
        Book b = bay(e, terminal, reservation);
        if (b.has("serial")) return release(b, reservation);
        return !hasObjVar(terminal, GUARD) && outpost_systems_civic.departure(reservation, terminal, actor);
    }

    /** A failed native handoff requires proof of the same stowed ship, or an actual arrival. */
    public static boolean settleBay(String id, obj_id terminal, String reservation, obj_id leader, long serial)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M214");
        Book b = bay(e, terminal, reservation);
        if (serial <= 0 || outpost_systems_civic.inspectClearance(reservation, terminal, leader) != serial) return false;
        if (!b.has("serial"))
            return !hasObjVar(terminal, GUARD) && outpost_systems_civic.confirmClearance(reservation, terminal, leader, serial);
        if (b.num("serial") != serial) return false;
        if (b.matches("phase", "armed"))
        {
            obj_id ship = b.who("ship");
            if (!stowed(b.who("pilot"), ship))
            {
                messageTo(ship, "outpostProbeArrival", null, 0.0f, true);
                return false;
            }
            if (hasObjVar(ship, FLIGHT))
            {
                String[] r = getStringArrayObjVar(ship, FLIGHT);
                if (r == null || r.length != 9 || !matches(receipt(r), expected(b))) return false;
                drop(ship);
                if (hasObjVar(ship, FLIGHT)) return false;
            }
            b.put("phase", "stowed");
            b.commit();
            b = bay(e, terminal, reservation);
        }
        return release(b, reservation);
    }
}
