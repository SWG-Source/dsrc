package script.library;

import java.util.Arrays;
import script.obj_id;
import script.location;
import script.library.outpost_release.Entry;

/** M488. Run on the recipient, so cleanup outlives a temporary camp. One consent at a time per scope. */
public final class outpost_social_camp extends outpost_social
{
    private outpost_social_camp() {}

    static boolean ownsCamp(obj_id surveyor, obj_id camp) throws InterruptedException
    {
        return live(camp) && isInWorld(camp) && isInWorldCell(camp) && !camp.isBeingDestroyed()
            && playerHere(surveyor) && hasObjVar(surveyor, camping.VAR_PLAYER_CAMP)
            && camp.equals(getObjIdObjVar(surveyor, camping.VAR_PLAYER_CAMP))
            && surveyor.equals(camping.getCampOwner(camp))
            && (hasScript(camp, "item.camp.camp_advanced")
                || hasScript(camp, camping.SCRIPT_MASTER_OBJECT) && camping.getStatus(camp) == camping.STATUS_MAINTAIN);
    }

    static boolean authorized(Book b) throws InterruptedException
    {
        if (!b.witnessed("ticket") || !b.alive("until") || b.has("closed")) return false;
        obj_id surveyor = b.who("surveyor"), camp = b.who("camp"), group = b.who("group");
        return grouped(group, b.host) && grouped(group, surveyor) && ownsCamp(surveyor, camp)
            && b.setting("scene").equals(getLocation(camp).area) && !isIgnoring(b.host, getPlayerName(surveyor))
            && !isIgnoring(surveyor, getPlayerName(b.host)) && (!b.has("source") || outpost_social_expedition.senderActive(b));
    }

    public static long inviteCamp(String id, obj_id recipient, obj_id surveyor, obj_id camp)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M488");
        return invite(new Book(e, recipient, "scene", "seconds"), surveyor, camp, null);
    }

    static long invite(Book b, obj_id surveyor, obj_id camp, String source) throws InterruptedException
    {
        obj_id recipient = b.host;
        check(b.rows.isEmpty() && !recipient.equals(surveyor) && playerHere(surveyor)
            && nearby(surveyor, camp, INTERACTION) && ownsCamp(surveyor, camp)
            && b.setting("scene").equals(getLocation(camp).area) && playerHere(recipient)
            && !isIgnoring(recipient, getPlayerName(surveyor)) && !isIgnoring(surveyor, getPlayerName(recipient)),
            "Close the earlier invitation or verify the camp and owner");
        obj_id group = getGroupObject(surveyor);
        check(grouped(group, surveyor) && grouped(group, recipient), "Only current group members can share the camp");
        if (source != null) b.put("source", source);
        b.put("ticket", b.next());
        b.put("until", b.until("seconds"));
        b.put("group", group);
        b.put("surveyor", surveyor);
        b.put("camp", camp);
        long ticket = b.commit();
        b.witness("ticket");
        return ticket;
    }

    private static boolean present(obj_id player, obj_id marker)
    {
        obj_id[] ids = getWaypointsInDatapad(player);
        check(ids != null, "Datapad unavailable");
        return Arrays.asList(ids).contains(marker);
    }

    private static boolean cleanup(Book b) throws InterruptedException
    {
        if (b.has("waypoint"))
        {
            if (!playerHere(b.host)) return false;
            obj_id marker = b.who("waypoint");
            if (present(b.host, marker))
            {
                setWaypointActive(marker, false);
                destroyWaypointInDatapad(marker, b.host);
                if (present(b.host, marker)) return false;
            }
        }
        b.rows.clear();
        b.commit();
        utils.removeScriptVar(b.host, b.key + ".active");
        return true;
    }

    private static boolean close(Book b) throws InterruptedException
    {
        if (!b.has("ticket")) return true;
        if (!b.has("closed"))
        {
            b.put("closed", b.num("ticket"));
            b.commit();
            b = new Book(b.rule, b.host, "scene", "seconds");
        }
        return cleanup(b);
    }

    /** Only an authenticated recipient acceptance reaches this method. No coordinates ride in the invite. */
    public static boolean acceptCamp(String id, obj_id recipient, long ticket) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M488");
        Book b = new Book(e, recipient, "scene", "seconds");
        if (!b.has("ticket") || b.num("ticket") != ticket) return false;
        if (!authorized(b))
        {
            close(b);
            return false;
        }
        if (!b.has("waypoint"))
        {
            // Reserve a slot at the recipient's own location. Its identity is durable before disclosing camp data.
            obj_id marker = createWaypointInDatapadWithLimits(recipient, getLocation(recipient));
            if (!isIdValid(marker)) return false;
            try
            {
                b.put("waypoint", marker);
                b.commit();
            }
            catch (RuntimeException failed)
            {
                destroyWaypointInDatapad(marker, recipient);
                throw failed;
            }
            b = new Book(e, recipient, "scene", "seconds");
        }
        obj_id marker = b.who("waypoint");
        if (!authorized(b) || !present(recipient, marker))
        {
            close(b);
            return false;
        }
        if (b.has("delivered")) return true;
        location where = getLocation(b.who("camp"));
        setWaypointName(marker, "Shared campsite");
        setWaypointLocation(marker, where);
        location stored = getWaypointLocation(marker);
        if (!authorized(b) || !sameFrame(where, stored) || stored.x != where.x || stored.z != where.z)
        {
            close(b);
            return false;
        }
        setWaypointActive(marker, true);
        if (!getWaypointActive(marker) || !authorized(b))
        {
            close(b);
            return false;
        }
        b.put("delivered", ticket);
        b.commit();
        return true;
    }

    /** Member-left, camp closure or withdrawal refers to the exact invitation. */
    public static boolean withdrawCamp(String id, obj_id recipient, obj_id source, long ticket)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M488");
        Book b = new Book(e, recipient, "scene", "seconds");
        if (!b.has("ticket") || b.num("ticket") != ticket) return true;
        check(recipient.equals(source) || b.is("surveyor", source) || b.is("camp", source), "Unrelated camp event");
        return close(b);
    }

    /** Run on group changes, timer, logout and before displaying a reconnected recipient's datapad. */
    public static boolean sweepCamp(String id, obj_id recipient) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M488");
        Book b = new Book(e, recipient, "scene", "seconds");
        return !b.has("ticket") || (authorized(b) && (!b.has("waypoint") || present(recipient, b.who("waypoint"))))
            || close(b);
    }
}
