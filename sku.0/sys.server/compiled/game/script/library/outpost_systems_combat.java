package script.library;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import script.dictionary;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Narrow additions to existing NPC, instance and GCW controllers. */
public final class outpost_systems_combat extends outpost_systems
{
    private outpost_systems_combat() {}

    private static final String WARNED = "outpost.systems.warning";
    private static final String HOLD = "outpost.systems.return.";

    /** One existing creature. Called on its real entered and exited combat events. */
    public static boolean encounter(String id, obj_id creature, boolean entering) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.encounter/1");
        if (!runsOn(creature) || !exact(e, "spawn", identity(creature)) || !isNpcCreature(creature)
            || isPlayer(creature) || isDead(creature) || isIncapacitated(creature)
            || pet_lib.isPet(creature) || isIdValid(getMaster(creature)) || !isInWorldCell(creature)
            || !exact(e, "actors", getCreatureName(creature)) || e.integer("cap") != 1
            || !exact(e, "behavior", "native-leash") || !exact(e, "credit", "engine")
            || !exact(e, "phases", "warn-return") || !exact(e, "leash", "home"))
            return false;
        location here = getLocation(creature);
        location home = aiGetHomeLocation(creature);
        location anchor = aiGetLeashAnchorLocation(creature);
        float leash = aiGetLeashRadius();
        if (!sameFrame(here, home) || !sameFrame(here, anchor) || !(leash > 0) || !Float.isFinite(leash))
            return false;
        float route = getDistance(home, anchor);
        if (!(route >= 0 && route <= leash))
            return false;
        String[] cues = e.list("cues");
        if (cues.length != 2 || entering != ai_lib.isInCombat(creature))
            return false;
        if (entering)
        {
            if (!atRegion(creature, e.list("zone")) || utils.hasScriptVar(creature, WARNED)
                || !utils.setScriptVar(creature, WARNED, e.fingerprint))
                return false;
            chat.chat(creature, line(cues[0]));
            return true;
        }
        if (!utils.hasScriptVar(creature, WARNED)
            || !e.fingerprint.equals(utils.getStringScriptVar(creature, WARNED))
            || !utils.removeScriptVar(creature, WARNED))
            return false;
        float distance = getDistance(here, anchor);
        if (Float.isFinite(distance) && distance > leash && !isIdValid(getHateTarget(creature)))
        {
            chat.chat(creature, line(cues[1]));
            pathTo(creature, home);
        }
        return true;
    }

    private static boolean locationField(dictionary row, String name)
    {
        String raw = row.getString(name);
        if (raw == null)
            return false;
        String[] loc = raw.split(",", -1);
        if (loc.length != 4 || loc[3].trim().isEmpty())
            return false;
        try
        {
            for (int i = 0; i < 3; ++i)
                if (!Float.isFinite(Float.parseFloat(loc[i])))
                    return false;
        }
        catch (NumberFormatException invalid)
        {
            return false;
        }
        return true;
    }

    private static boolean activeRun(Entry e, obj_id controller, obj_id player) throws InterruptedException
    {
        if (!runsOn(controller) || !isIdValid(player) || !exact(e, "zone", instance.getInstanceName(controller))
            || !exact(e, "difficulty", "native") || !exact(e, "roster", "owner-party")
            || !exact(e, "join", "return-only") || !exact(e, "lockout", "daily")
            || !exact(e, "checkpoints", "enter_one") || !exact(e, "exit", "exit_one"))
            return false;
        dictionary row = dataTableGetRow(instance.INSTANCE_DATATABLE, e.value("zone"));
        if (row == null || row.isEmpty() || row.getInt("lockoutTimer") != instance.RESET_DAILY
            || !locationField(row, "enter_one") || !locationField(row, "exit_one")
            || e.integer("capacity") != row.getInt("max_players") || instance.getInstanceTeam(controller) != 1)
            return false;
        obj_id owner = instance.getInstanceOwner(controller);
        int start = instance.getInstanceStartTime(controller);
        int now = getGameTime();
        if (!isIdValid(owner) || owner.equals(controller) || start < 0 || now < start
            || (long)now >= (long)start + row.getInt("time_limit"))
            return false;
        obj_id[] roster = instance.getPlayersInPlayerList(instance.getPlayerList(controller, 1));
        if (roster == null || roster.length == 0 || roster.length > e.integer("capacity")
            || !"none".equals(instance.getPlayerList(controller, 2)))
            return false;
        Set<obj_id> members = new HashSet<>();
        for (obj_id member : roster)
            if (!isIdValid(member) || !members.add(member))
                return false;
        return members.contains(player) && members.contains(owner);
    }

    private static String runKey(Entry e, obj_id controller) throws InterruptedException
    {
        return e.fingerprint + "/" + identity(instance.getInstanceOwner(controller))
            + "/" + instance.getInstanceStartTime(controller);
    }

    /** On server-observed disconnection only. The native team list still owns capacity. */
    public static boolean reserveReturn(String id, obj_id controller, obj_id player) throws InterruptedException
    {
        return reserveReturn(id, controller, player, getCalendarTime());
    }

    public static boolean reserveReturn(String id, obj_id controller, obj_id player, int observedAt) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.instance/1");
        if (observedAt <= 0 || !activeRun(e, controller, player) || isPlayerConnected(player))
            return false;
        String key = HOLD + identity(player);
        String run = runKey(e, controller);
        long now = clock();
        long began = observedAt * 1000L;
        long end = Math.addExact(began, e.number("reconnect"));
        if (began > now || now >= end)
            return false;
        if (utils.hasScriptVar(controller, key))
        {
            String[] hold = utils.getStringArrayScriptVar(controller, key);
            if (hold == null || hold.length != 2)
                return false;
            if (run.equals(hold[0]))
                return now < Long.parseLong(hold[1]);
            // Replacing the policy during the same run must not renew a reservation.
            if (hold[0].endsWith(run.substring(run.indexOf('/'))))
                return false;
        }
        return utils.setScriptVar(controller, key, new String[] {run, Long.toString(end)});
    }

    /** Called with the native manager's session end event. Holds are local to this controller. */
    public static void endReturns(String id, obj_id controller) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.instance/1");
        if (runsOn(controller) && hasScript(controller, "systems.instance.instance_manager")
            && exact(e, "zone", instance.getInstanceName(controller)))
            utils.removeScriptVarTree(controller, HOLD.substring(0, HOLD.length() - 1));
    }

    private static boolean sameLockout(Entry e, obj_id controller, obj_id player) throws InterruptedException
    {
        String data = getStringObjVar(player, instance.PLAYER_INSTANCE + "." + e.value("zone"));
        if (data == null)
            return false;
        // The native record contains UTC reset, controller, owner and game-time start.
        String[] lock = data.split("_", -1);
        if (lock.length != 4 || !lock[0].matches("[1-9][0-9]{0,9}"))
            return false;
        return Long.parseLong(lock[0]) > getCalendarTime() && identity(controller).equals(lock[1])
            && identity(instance.getInstanceOwner(controller)).equals(lock[2])
            && Integer.toString(instance.getInstanceStartTime(controller)).equals(lock[3]);
    }

    /** Resolve only an unexpired native lock. This lookup never edits the player's lockout. */
    public static obj_id returnController(String id, obj_id player) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.instance/1");
        if (!live(player) || !isPlayer(player))
            return null;
        String data = getStringObjVar(player, instance.PLAYER_INSTANCE + "." + e.value("zone"));
        String[] fields = data == null ? null : data.split("_", -1);
        if (fields == null || fields.length != 4 || !fields[1].matches("[1-9][0-9]{0,18}"))
            return null;
        obj_id controller;
        try
        {
            controller = obj_id.getObjId(Long.parseLong(fields[1]));
        }
        catch (NumberFormatException ex)
        {
            return null;
        }
        return live(controller) && hasScript(controller, "systems.instance.instance_manager")
            && exact(e, "zone", instance.getInstanceName(controller)) && sameLockout(e, controller, player)
            ? controller : null;
    }

    /**
     * The stock manager calls this after its own capacity and owner checks.
     * An enrolled manager keeps the original places on team one. New members
     * can take only unallocated places. A roster member must prove a return.
     */
    public static boolean allowInstanceEntry(obj_id controller, obj_id player, int team)
        throws InterruptedException
    {
        final String watch = "outpost.systems.return_watch";
        if (!runsOn(controller) || !hasScript(controller, watch)
            || !hasScript(controller, "systems.instance.instance_manager") || !isIdValid(player) || team != 1)
            return false;
        Entry e = outpost_systems_menu.binding(controller, "return", "galaxy.instance/1");
        if (e == null || !activeRun(e, controller, instance.getInstanceOwner(controller)))
            return false;
        // A remote actor or an incomplete watcher cannot prove the current party
        // or lockout. Never infer unused capacity from a character we cannot see.
        if (!playerHere(player) || !player.isLoaded() || !player.isAuthoritative()
            || !hasScript(player, watch) || !instance.isFlaggedForInstance(player, e.value("zone"))
            || ai_lib.isInCombat(player))
            return false;
        Entry actor = outpost_systems_menu.binding(player, "return", "galaxy.instance/1");
        if (actor == null || !e.id.equals(actor.id) || !e.fingerprint.equals(actor.fingerprint))
            return false;
        String firstTeam = instance.getPlayerList(controller, 1);
        if (!instance.isPlayerInPlayerList(player, firstTeam))
        {
            obj_id[] roster = instance.getPlayersInPlayerList(firstTeam);
            // The native request has already cleared expired lockouts. A player
            // carrying any remaining record is not a first-time participant.
            obj_id owner = instance.getInstanceOwner(controller);
            obj_id group = getGroupObject(player);
            if (!playerHere(owner) || !isIdValid(group) || !group.equals(getGroupObject(owner))
                || hasObjVar(player, instance.PLAYER_INSTANCE + "." + e.value("zone")))
                return false;
            obj_id[] party = getGroupMemberIds(group);
            return roster != null && roster.length < e.integer("capacity")
                && !utils.hasScriptVar(controller, HOLD + identity(player))
                && party != null && Arrays.asList(party).contains(player) && Arrays.asList(party).contains(owner);
        }
        return rejoin(e.id, controller, player);
    }

    /** Additional gate immediately before the stock manager accepts this returning team member. */
    public static boolean rejoin(String id, obj_id controller, obj_id player) throws InterruptedException
    {
        return returnCheck(id, controller, player, true);
    }

    /** A terminal read is deliberately unable to consume a return or move the player. */
    public static boolean returnEligible(String id, obj_id controller, obj_id player) throws InterruptedException
    {
        return returnCheck(id, controller, player, false);
    }

    private static boolean returnCheck(String id, obj_id controller, obj_id player, boolean consume) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.instance/1");
        if (!playerHere(player) || !activeRun(e, controller, player) || !sameLockout(e, controller, player)
            || !instance.isFlaggedForInstance(player, e.value("zone")) || ai_lib.isInCombat(player))
            return false;
        String key = HOLD + identity(player);
        if (!utils.hasScriptVar(controller, key))
            return false;
        String[] hold = utils.getStringArrayScriptVar(controller, key);
        if (hold == null || hold.length != 2 || !runKey(e, controller).equals(hold[0])
            || clock() >= Long.parseLong(hold[1]))
            return false;
        obj_id group = getGroupObject(player);
        obj_id owner = instance.getInstanceOwner(controller);
        if (!isIdValid(group) || !live(owner) || !group.equals(getGroupObject(owner)))
            return false;
        obj_id[] party = getGroupMemberIds(group);
        if (party == null || !Arrays.asList(party).contains(player) || !Arrays.asList(party).contains(owner))
            return false;
        int row = locations.getBuildoutAreaRow(controller);
        location here = getLocation(controller);
        if (here == null || row < 0 || utils.getCoordinatesInBuildoutRow(here.area, row) == null)
            return false;
        obj_id[] inside = utils.getPlayersInBuildoutRow(here.area, row);
        if (inside == null || inside.length == 0 || inside.length >= e.integer("capacity"))
            return false;
        String roster = instance.getPlayerList(controller, 1);
        for (obj_id member : inside)
            if (!isIdValid(member) || player.equals(member) || !Arrays.asList(party).contains(member)
                || !instance.isPlayerInPlayerList(member, roster))
                return false;
        return !consume || utils.removeScriptVar(controller, key);
    }

    /** Verify an existing service in a physically present GCW region. Never change scores or titles. */
    public static boolean faction(String id, obj_id provider, obj_id player, String service) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.faction/1");
        if (!runsOn(provider) || !nearby(player, provider, INTERACTION) || isPlayer(provider)
            || (isMob(provider) && (isDead(provider) || isIncapacitated(provider)))
            || !open(e, clock()) || !exact(e, "credit", "engine") || !exact(e, "eligibility", "controlling-side")
            || !exact(e, "allegiance", "on-duty") || !contains(e.list("services"), service)
            || !service.equals(getStringObjVar(provider, "outpost.systems.service"))
            || !atRegion(provider, e.list("territory")) || !atRegion(player, e.list("territory"))
            || !exact(e, "territory", gcw.getGcwRegion(provider)) || !exact(e, "territory", gcw.getGcwRegion(player)))
            return false;
        int score = gcw.getImperialPercentileByRegion(provider);
        String owner = gcw.getRegionFactionOwner(provider);
        if (score < 0 || score > 100 || !contains(e.list("factions"), owner) || factions.isOnLeave(player)
            || !("imperial".equals(owner) ? factions.isImperial(player) : "rebel".equals(owner) && factions.isRebel(player)))
            return false;
        int rank = pvpGetCurrentGcwRank(player);
        String[] bounds = parts(e.value("standing"), "\\.\\.", 2);
        float standing = factions.getFactionStanding(player, owner);
        return rank >= 0 && rank <= factions.MAXIMUM_RANK && contains(e.list("ranks"), Integer.toString(rank))
            && standing >= Integer.parseInt(bounds[0]) && standing <= Integer.parseInt(bounds[1])
            && standing >= factions.FACTION_RATING_MIN && standing <= factions.FACTION_RATING_MAX;
    }
}
