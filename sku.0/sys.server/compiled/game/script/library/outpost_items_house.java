package script.library;

import java.time.Instant;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Installed furniture, fixed venue services and one-room travel. */
public final class outpost_items_house extends outpost_items_support
{
    private outpost_items_house() {}

    private static final String SWITCH_TIME = ROOT + "powerTime";

    static void fixture(obj_id object)
    {
        requireState(here(object) && getGameObjectType(object) == GOT_misc_furniture &&
            !isInSecureTrade(object) && getContainerType(object) == 0,
            "Use a dedicated, freestanding piece of furniture.");
    }

    private static void singleRoom(obj_id item, String cell)
    {
        requireState(cell.equals(getCellName(getLocation(item).cell)),
            "This installation belongs in a different room.");
    }

    /** Only the heading of an existing, reviewed, rotationally symmetric object may change. */
    public static void placement(String id, obj_id player, obj_id item, int yaw) throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.placement/1");
        installed(item, rule);
        matchingTemplate(item, rule.value("item"));
        exact(rule, "parent", "player-house");
        exact(rule, "clearance", "rotation-invariant");
        exact(rule, "packing", "native-single-item");
        peaceful(player);
        fixture(item);
        room(player, item, true);
        singleRoom(item, rule.value("cell"));
        selected(rule, "rotations", Integer.toString(yaw));
        requireState(yaw >= 0 && yaw < 360 && rule.integer("cost") == 1 &&
            canManipulate(player, item, true, true, travel.MAXIMUM_TERMINAL_DISTANCE, false),
            "This item cannot be turned here.");
        requireState(setYaw(item, yaw), "The server refused this rotation.");
        float actual = getYaw(item);
        requireState(Float.isFinite(actual) && actual != -1 && Math.floorMod(Math.round(actual), 360) == yaw,
            "The new heading is unconfirmed. Inspect the fixture before turning it again.");
        sendDirtyObjectMenuNotification(item);
    }

    // A pending value prevents a failed or interrupted edit from looking like
    // a completed switch. A retained timestamp also distinguishes off/on/off.
    static long switchRevision(obj_id fixture)
    {
        if (!hasObjVar(fixture, SWITCH_TIME))
            return 0;
        String stamp = getStringObjVar(fixture, SWITCH_TIME);
        requireState(stamp != null && stamp.matches("[1-9][0-9]{0,18}"),
            "This switch needs operator reconciliation.");
        return Long.parseLong(stamp);
    }

    static boolean canSwitch(Entry rule, obj_id object)
    {
        String current = hasCondition(object, CONDITION_ON) ? "on" : "off";
        return current.equals(rule.value("states")) && !current.equals(rule.value("transition"));
    }

    /** A radial offer records the source state and previous successful operation. */
    public static void interaction(String id, obj_id player, obj_id object, long expectedRevision)
        throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.interaction/1");
        installed(object, rule);
        exact(rule, "verb", "set-power");
        exact(rule, "parameters", "owner-only");
        matchingTemplate(object, rule.value("provider"));
        fixture(object);
        peaceful(player);
        room(player, object, true);
        requireState(canSwitch(rule, object), "This switch has changed. Reopen the menu.");
        changePower(rule, object, expectedRevision, rule.number("cooldown"), "on".equals(rule.value("transition")));
    }

    static void changePower(Entry rule, obj_id object, long expectedRevision, long cooldown, boolean on)
    {
        long last = switchRevision(object);
        long now = System.currentTimeMillis();
        requireState(last == expectedRevision && hasCondition(object, CONDITION_ON) != on,
            "Reopen the menu to see the current switch state.");
        requireState(now > last && cooldown >= 0 && now - last >= cooldown,
            "The switch is cooling down.");
        String pending = "pending." + rule.fingerprint + "." + last + "." + now + (on ? ".on" : ".off");
        requireState(setObjVar(object, SWITCH_TIME, pending) && pending.equals(getStringObjVar(object, SWITCH_TIME)),
            "The current switch state could not be reserved.");
        boolean changed = on ? setCondition(object, CONDITION_ON) : clearCondition(object, CONDITION_ON);
        requireState(changed && hasCondition(object, CONDITION_ON) == on &&
            setObjVar(object, SWITCH_TIME, Long.toString(now)) && switchRevision(object) == now,
            "Check the fixture with the operator before another change.");
        sendDirtyObjectMenuNotification(object);
    }

    private static void stationaryActor(obj_id npc) throws InterruptedException
    {
        requireState(here(npc) && isNpcCreature(npc) && !isPlayer(npc) && !isIdValid(getMaster(npc)) &&
            isInvulnerable(npc) && !isDead(npc) && !combat.isInCombat(npc) && getMovementSpeed(npc) == 0,
            "A dedicated stationary venue actor is required.");
    }

    private static int projection(String quality)
    {
        switch (quality)
        {
            case "quality1": return HOLOGRAM_TYPE1_QUALITY1;
            case "quality2": return HOLOGRAM_TYPE1_QUALITY2;
            case "quality3": return HOLOGRAM_TYPE1_QUALITY3;
            case "quality4": return HOLOGRAM_TYPE1_QUALITY4;
            default: throw new IllegalArgumentException("Unsupported hologram quality.");
        }
    }

    /** Rotate among approved projections of the installed model, without copying equipment. */
    public static void exhibit(String id, obj_id player, obj_id display) throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.exhibit/1");
        installed(display, rule);
        matchingTemplate(display, rule.value("display"));
        exact(rule, "source", "resident-hologram");
        exact(rule, "slot", "projection");
        exact(rule, "transform", "fixed-origin");
        exact(rule, "audience", "native-visibility");
        stationaryActor(display);
        room(player, display, true);
        obj_id owner = getOwner(display);
        requireState(!isIdValid(owner) || same(owner, player), "Another owner controls this display.");
        obj_id inventory = utils.getInventoryContainer(display);
        if (isIdValid(inventory))
        {
            requireState(here(inventory) && same(getContainedBy(inventory), display) && getFilledVolume(inventory) == 0,
                "The hologram cannot hold inventory.");
            obj_id[] contents = getContents(inventory);
            requireState(contents == null || contents.length == 0, "The hologram cannot hold inventory.");
        }
        requireState(rule.integer("attachments") == 0 && rule.value("model").equals(getAppearance(display)),
            "The display must use its approved model without additional attachments.");
        int current = getHologramType(display);
        String[] choices = rule.list("variants");
        for (int i = 0; i < choices.length; ++i)
        {
            if (current != projection(choices[i]))
                continue;
            int next = projection(choices[(i + 1) % choices.length]);
            requireState(next != current && setHologramType(display, next) && getHologramType(display) == next,
                "The projection did not change.");
            return;
        }
        throw new IllegalArgumentException("The active projection is outside the reviewed variants.");
    }

    /** An existing, dedicated actor can greet an authorized visitor once per live binding. */
    public static void hireling(String id, obj_id player, obj_id npc) throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.hireling/1");
        installed(npc, rule);
        exact(rule, "role", "greeter");
        exact(rule, "trade", "disabled");
        stationaryActor(npc);
        selected(rule, "appearances", getTemplateName(npc));
        obj_id building = room(player, npc, false);
        requireState(npc.getValue() == rule.number("contract") && rule.integer("staffing") == 1 &&
            same(getOwner(building), getOwner(npc)), "The greeter’s lease has changed.");
        String seen = ROOT + "greet.g" + rule.value("contract");
        requireState(!utils.hasScriptVar(player, seen) || !rule.fingerprint.equals(utils.getStringScriptVar(player, seen)),
            "This greeter already welcomed you.");
        requireState(utils.setScriptVar(player, seen, rule.fingerprint), "The greeting is unavailable.");
        sendSystemMessage(player, line(rule.value("greeting")));
    }

    /** The engine performs a synchronous local move. There is no debit, cross-cell warp or delayed arrival. */
    public static void transit(String id, obj_id player, obj_id origin) throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.transit/1");
        installed(origin, rule);
        exact(rule, "mode", "same-cell");
        exact(rule, "travelers", "owner");
        exact(rule, "fallback", "retain-origin");
        exact(rule, "fare", "free");
        requireState(rule.integer("capacity") == 1 && rule.integer("cooldown") == 0 &&
            rule.number("deployment") == outpost_release.sequence() && origin.getValue() == rule.number("origin"),
            "The reviewed route is out of date.");
        peaceful(player);
        room(player, origin, true);
        location departure = getLocation(origin);
        obj_id destination = obj_id.getObjId(rule.number("destination"));
        // Only the departure marker needs to be within terminal range. The
        // arrival marker must be installed in the very same authoritative cell.
        requireState(here(destination) && !same(origin, destination) && isInWorld(destination) &&
            same(departure.cell, getContainedBy(destination)) && pinned(destination, rule, ROOT + "arrival"),
            "The destination is unavailable. Remain at the departure point.");
        location arrival = getLocation(destination);
        String[] point = rule.value("arrival").split("[@,]", -1);
        requireState(point.length == 4 && finite(arrival) && same(departure.cell, arrival.cell) &&
            departure.area.equals(arrival.area) && point[0].equals(getCellName(arrival.cell)) &&
            arrival.x == Float.parseFloat(point[1]) && arrival.y == Float.parseFloat(point[2]) &&
            arrival.z == Float.parseFloat(point[3]), "The arrival marker moved. Ask the operator to review it.");
        float radius = getObjectCollisionRadius(player), mobility = getMovementPercent(player);
        requireState(getPosture(player) == POSTURE_UPRIGHT && !buff.isParalyzed(player) &&
            getState(player, STATE_FROZEN) == 0 && getState(player, STATE_STUNNED) == 0 &&
            Float.isFinite(mobility) && mobility > 0 &&
            getObjectCollisionRadius(destination) == 0 && Float.isFinite(radius) && radius > 0 &&
            outpost_clearance.standing(arrival, radius) && canSee(player, arrival),
            "The arrival point is obstructed or movement is restricted.");
        obj_id[] nearby = getCreaturesInRange(arrival, radius);
        if (nearby != null)
            for (obj_id other : nearby)
                requireState(same(player, other), "The arrival point is occupied.");
        requireState(setLocation(player, new location(arrival)), "The server refused this move.");
        location reached = getLocation(player);
        requireState(finite(reached) && same(arrival.cell, reached.cell) && arrival.area.equals(reached.area) &&
            getDistance(arrival, reached) == 0, "Arrival is unconfirmed. Check the character’s actual location.");
    }

    /** Additional veto in OnAboutToReceiveItem. The engine remains the single inventory writer. */
    public static void facility(String id, obj_id player, obj_id unit, obj_id source, obj_id item)
        throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.facility/1");
        installed(unit, rule);
        matchingTemplate(unit, rule.value("facility"));
        exact(rule, "access", "owner");
        exact(rule, "modifiers", "none");
        exact(rule, "retirement", "allow-withdrawal");
        obj_id building = room(player, unit, true);
        singleRoom(unit, rule.value("cell"));
        requireState(building.getValue() == rule.number("structure") && !isInSecureTrade(unit) &&
            same(source, directInventory(player, item)), "Use the owner’s direct inventory at the registered building.");
        String[] window = rule.value("schedule").split("/", -1);
        long now = getCalendarTime();
        requireState(window.length == 2 && now >= Instant.parse(window[0]).getEpochSecond() &&
            now < Instant.parse(window[1]).getEpochSecond(), "Deposits are closed. Withdrawals remain available.");
        selected(rule, "contents", getTemplateName(item));
        requireState(getContainerType(item) == 0 && !isMob(item) && !utils.isItemNoDrop(item),
            "Only ordinary loose items are allowed in this storage unit.");
        int used = getFilledVolume(unit), free = getVolumeFree(unit), cost = getVolume(item);
        int limit = rule.integer("capacity");
        requireState(used >= 0 && cost > 0 && cost <= free && limit <= getTotalVolume(unit) &&
            (long) used + cost <= limit, "There is insufficient approved storage space.");
    }
}
