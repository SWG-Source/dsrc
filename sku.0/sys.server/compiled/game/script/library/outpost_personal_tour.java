package script.library;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** A tour moves the existing consenting venue's guide, never its guests.
 * Routes consist of successive visible anchors. Every entry and exit is checked
 * against the real building and cell permissions at the moment of travel. */
public final class outpost_personal_tour extends outpost_personal
{
    private outpost_personal_tour() {}
    private static final String STATE = "outpost.tour.current";

    private static final class Tour
    {
        final Entry rule;
        final Terms terms;
        final obj_id guide, building;
        final String[] rooms, points;
        final List<obj_id> guests = new ArrayList<>();
        int at, started, waitingSince, step = 1;
        boolean returning;

        Tour(Entry approved, obj_id guide) throws InterruptedException
        {
            this.guide = guide;
            rule = approved;
            terms = hosted(rule, guide);
            Entry contract = outpost_extension.binding(rule);
            outpost_items_support.installed(guide,contract);
            ensure(outpost_rules.seal(guide,contract) != null, "The venue is closed");
            rooms = terms.string("rooms").split(",");
            points = terms.string("waypoints").split(",");
            location loc = getLocation(guide);
            ensure(validPoint(loc) && liveObject(loc.cell) && sameId(getContainedBy(guide), loc.cell) &&
                isMob(guide) && !isPlayer(guide) && isInWorld(guide) && !isDead(guide) &&
                !isIncapacitated(guide) && getGameTime() > 0 && contract.number("contract") == guide.getValue() &&
                Arrays.asList(contract.list("appearances")).contains(getTemplateName(guide)), "No active venue guide");
            building = getContainedBy(loc.cell);
            ensure(liveObject(building) && terms.string("building").equals(oid(building)) &&
                player_structure.isPlayerStructure(building) && sameId(getOwner(guide), getOwner(building)),
                "The tour must stay at its contracted venue");
            if (utils.hasScriptVar(guide, STATE))
            {
                String[] data = utils.getStringArrayScriptVar(guide, STATE);
                ensure(data != null && data.length >= 5 && rule.fingerprint.equals(data[0]), "Retire the old tour first");
                at = Integer.parseInt(data[1]);
                started = Integer.parseInt(data[2]);
                returning = "back".equals(data[3]);
                if (data[3].startsWith("wait/"))
                {
                    waitingSince = Integer.parseInt(data[3].substring(5));
                    ensure(started == 0 && waitingSince > 0, "Invalid tour regroup time");
                }
                else ensure(returning || "out".equals(data[3]), "Invalid tour direction");
                ensure(at >= 0 && at < rooms.length && started >= 0, "Invalid tour waypoint");
                step = Integer.parseInt(data[4]);
                ensure((step == 1 || step == -1) && at+step >= 0 && at+step < rooms.length, "Invalid tour leg");
                for (int n = 5; n < data.length; n++) guests.add(obj_id.getObjId(exactLong(data[n])));
                if (guests.isEmpty())
                {
                    if (started != 0) halt();
                    save();
                }
                else if (started == 0)
                    regroup();
            }
            if (guests.isEmpty())
            {
                // The last guest can leave between a doorway crossing
                // and the arrival pulse. Re-read the guide's actual room.
                at = Arrays.asList(rooms).indexOf(getCellName(getLocation(guide).cell));
                step = at == rooms.length-1 ? -1 : 1;
                ensure(at >= 0, "Place the guide on its approved route");
            }
        }

        void save() throws InterruptedException
        {
            if (guests.isEmpty())
            {
                ensure(started == 0, "Stop the guide before releasing the tour");
                if (utils.hasScriptVar(guide,STATE))
                    ensure(utils.removeScriptVar(guide,STATE), "Could not release the previous tour");
                return;
            }
            String[] data = new String[5 + guests.size()];
            data[0] = rule.fingerprint;
            data[1] = Integer.toString(at);
            data[2] = Integer.toString(started);
            data[3] = returning ? "back" : waitingSince > 0 ? "wait/" + waitingSince : "out";
            data[4] = Integer.toString(step);
            for (int i = 0; i < guests.size(); i++) data[i+5] = oid(guests.get(i));
            ensure(utils.setScriptVar(guide,STATE,data) && Arrays.equals(data,utils.getStringArrayScriptVar(guide,STATE)),
                "Could not record the tour");
        }

        location anchor(int index)
        {
            obj_id cell = getCellId(building, rooms[index]);
            ensure(liveObject(cell) && sameId(getContainedBy(cell),building) &&
                rooms[index].equals(getCellName(cell)), "A room is unavailable");
            String[] axes = points[index].split(":");
            location p = new location(Integer.parseInt(axes[0])/100f, Integer.parseInt(axes[1])/100f,
                Integer.parseInt(axes[2])/100f, getLocation(guide).area,cell);
            ensure(isValidInteriorLocation(p), "A waypoint is no longer on the floor");
            return p;
        }

        boolean allowed(obj_id guest, location p) throws InterruptedException
        {
            return liveObject(guest) && isPlayer(guest) && isPlayerConnected(guest) && isInWorld(guest) &&
                !isDead(guest) && !isIncapacitated(guest) && !player_structure.isBanned(building,guest) &&
                (sameId(getOwner(building),guest) || permissionsIsPublic(building) ||
                    player_structure.canEnter(building,guest)) && permissionsIsAllowed(p.cell,guest);
        }

        boolean inVenue(obj_id guest) throws InterruptedException
        {
            location p = getLocation(guest);
            return validPoint(p) && liveObject(p.cell) && sameId(building,getContainedBy(p.cell));
        }

        boolean everyone(location p) throws InterruptedException
        {
            for (obj_id guest : guests) if (!allowed(guest,p) || !inVenue(guest)) return false;
            return true;
        }

        boolean nearby(obj_id actor)
        {
            return separation(getLocation(actor),getLocation(guide))*100 <= terms.number("gatherCm") &&
                canSee(actor,guide);
        }

        // Check the current room only. Denial at the next doorway must
        // hold the entire party, never remove a guest to permit departure.
        void regroup() throws InterruptedException
        {
            location here = anchor(at);
            if (!sameCell(getLocation(guide),here))
            {
                release("The guide changed rooms. Join again at the new stop.");
                return;
            }
            boolean waiting = false;
            for (obj_id guest : guests)
            {
                if (!allowed(guest,here))
                {
                    release("The tour ended because a guest is unavailable or lost access. Join again at the guide.");
                    return;
                }
                if (!inVenue(guest))
                {
                    release("The tour ended because a guest left the venue. Join again at the guide.");
                    return;
                }
                if (!nearby(guest)) waiting = true;
            }
            int now = getGameTime();
            if (waiting && waitingSince > 0 &&
                (now < waitingSince || now - waitingSince >= terms.number("legTimeoutSec")))
            {
                release("The group did not reach the guide in time. Join again when everyone is together.");
                return;
            }
            if (waiting != (waitingSince > 0))
            {
                waitingSince = waiting ? now : 0;
                save();
            }
        }

        void release(String message) throws InterruptedException
        {
            halt();
            List<obj_id> previous = new ArrayList<>(guests);
            guests.clear();
            save();
            sendDirtyObjectMenuNotification(guide);
            for (obj_id guest : previous)
                if (liveObject(guest) && isPlayer(guest) && isPlayerConnected(guest))
                    sendSystemMessage(guest,message,null);
        }

        void halt()
        {
            stop(guide);
            started = 0;
            waitingSince = 0;
            returning = false;
        }

        void walk(location p, boolean back) throws InterruptedException
        {
            ensure(canSee(guide,p), "The next anchor must be visible through one open doorway");
            started = getGameTime();
            waitingSince = 0;
            returning = back;
            save();
            pathTo(guide,p);
        }
    }

    public static boolean member(String id, obj_id guide, obj_id actor) throws InterruptedException
    {
        return new Tour(outpost_extension.require(id, "M248"),guide).guests.contains(actor);
    }

    /** Each menu choice affects only the selecting guest. It cannot enlist a party by proxy. */
    public static void enroll(String id, obj_id guide, obj_id actor) throws InterruptedException
    {
        Tour t = new Tour(outpost_extension.require(id, "M248"),guide);
        playerHere(actor);
        ensure(t.started == 0 && t.guests.size() < t.terms.number("maxGuests") && !t.guests.contains(actor) &&
            sameCell(getLocation(guide),t.anchor(t.at)) &&
            t.allowed(actor,t.anchor(t.at)) && t.nearby(actor), "Join the guide in its current room");
        t.guests.add(actor);
        t.save();
    }

    public static void leave(String id, obj_id guide, obj_id actor) throws InterruptedException
    {
        Tour t = new Tour(outpost_extension.require(id, "M248"),guide);
        if (!t.guests.remove(actor)) return;
        if (t.guests.isEmpty()) t.halt();
        t.save();
    }

    public static boolean depart(String id, obj_id guide, obj_id actor) throws InterruptedException
    {
        Tour t = new Tour(outpost_extension.require(id, "M248"),guide);
        ensure(t.started == 0 && t.guests.contains(actor), "Choose a current tour");
        location here = t.anchor(t.at), next = t.anchor(t.at+t.step);
        ensure(sameCell(here,getLocation(guide)), "Regroup in the last approved room");
        if (!t.everyone(here) || !t.everyone(next)) return false;
        for (obj_id guest : t.guests) if (!t.nearby(guest)) return false;
        t.walk(next,false);
        return true;
    }

    /** Continue the pulse only while someone is enrolled. Stop before attempting any retreat.
     * If access to the previous room is also gone the guide stays still and releases the group. */
    public static boolean checkRoute(String id, obj_id guide) throws InterruptedException
    {
        Tour t = new Tour(outpost_extension.require(id, "M248"),guide);
        if (t.started == 0) return !t.guests.isEmpty();
        location previous = t.anchor(t.at);
        location next = t.anchor(t.at+t.step);
        location here = getLocation(guide);
        long age = (long)getGameTime()-t.started;
        if (age < 0 || age >= t.terms.number("legTimeoutSec") || t.guests.isEmpty() ||
            (!sameCell(here,previous) && !sameCell(here,next)) || !t.everyone(previous))
        {
            t.release("The guide stopped. Check the room and regroup before joining a new tour.");
            return false;
        }
        if (!t.returning && !t.everyone(next))
        {
            t.halt();
            t.save();
            if (!sameCell(here,previous)) t.walk(previous,true);
            return true;
        }
        if (separation(here, t.returning ? previous : next)*100 <= t.terms.number("gatherCm"))
        {
            if (!t.returning) t.at += t.step;
            t.halt();
            if (t.at+t.step < 0 || t.at+t.step >= t.rooms.length)
            {
                t.step = -t.step;
                t.guests.clear();
            }
            t.save();
            sendDirtyObjectMenuNotification(guide);
            return !t.guests.isEmpty();
        }
        return true;
    }

    public static void cancel(obj_id guide) throws InterruptedException
    {
        if (!liveObject(guide) || !sameId(getSelf(),guide) || !utils.hasScriptVar(guide,STATE)) return;
        stop(guide);
        utils.removeScriptVar(guide,STATE);
    }
}
