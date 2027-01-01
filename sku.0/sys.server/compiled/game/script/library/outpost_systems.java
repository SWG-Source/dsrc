package script.library;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import script.combat_engine;
import script.custom_var;
import script.location;
import script.obj_id;
import script.ranged_int_custom_var;
import script.region;
import script.string_id;
import script.library.outpost_release.Entry;

/**
 * Hooks run synchronously from a reviewed server script. No arbitrary script,
 * target, field map or command line can be selected by a player.
 */
public class outpost_systems extends script.base_script
{
    // Same default interaction distance as sui.setAssociateRange(player, pid, target).
    static final float INTERACTION = 16.0f;

    static boolean live(obj_id object)
    {
        return isIdValid(object) && exists(object);
    }

    static boolean playerHere(obj_id player)
    {
        return live(player) && isPlayer(player) && isPlayerActive(player) && isPlayerConnected(player)
            && isInWorld(player) && !isDead(player) && !isIncapacitated(player);
    }

    static boolean runsOn(obj_id host)
    {
        return live(host) && host.equals(getSelf());
    }

    static boolean sameFrame(location first, location second)
    {
        return first != null && second != null && first.area != null && first.area.equals(second.area)
            && (isIdNull(first.cell) ? isIdNull(second.cell) : isIdValid(first.cell) && first.cell.equals(second.cell));
    }

    static boolean nearby(obj_id player, obj_id target, float metres)
    {
        if (!playerHere(player) || !live(target) || !isInWorld(target) || !Float.isFinite(metres) || metres < 0)
            return false;
        location from = getLocation(player);
        location to = getLocation(target);
        if (!sameFrame(from, to))
            return false;
        float distance = getDistance(from, to);
        return distance >= 0 && distance <= metres && canSee(player, target);
    }

    static boolean atRegion(obj_id actor, String[] names)
    {
        location here = getLocation(actor);
        if (here == null || !isInWorldCell(actor))
            return false;
        region[] regions = getRegionsAtPoint(here);
        if (regions != null)
            for (region r : regions)
                if (r != null && contains(names, r.getName()))
                    return true;
        return false;
    }

    static boolean contains(String[] items, String value)
    {
        return items != null && value != null && Arrays.asList(items).contains(value);
    }

    static boolean exact(Entry entry, String key, String expected)
    {
        return entry.value(key).equals(expected);
    }

    static String identity(obj_id actor)
    {
        return Long.toString(actor.getValue());
    }

    static String[] parts(String value, String separator, int count)
    {
        String[] result = value.split(separator, -1);
        if (result.length != count)
            throw new IllegalArgumentException("Unexpected Outpost record width");
        for (String item : result)
            if (item.isEmpty())
                throw new IllegalArgumentException("Incomplete Outpost record");
        return result;
    }

    static string_id line(String value)
    {
        String[] pair = parts(value, ":", 2);
        return new string_id(pair[0], pair[1]);
    }

    static long clock()
    {
        long seconds = getCalendarTime();
        if (seconds <= 0)
            throw new IllegalStateException("Galaxy clock unavailable");
        return seconds * 1000L;
    }

    static long[] window(Entry entry)
    {
        String[] pair = parts(entry.value("window"), "/", 2);
        long start = Long.parseLong(pair[0]);
        long end = Long.parseLong(pair[1]);
        if (start <= 0 || start >= end || end > Integer.MAX_VALUE)
            throw new IllegalArgumentException("Invalid Outpost calendar window");
        return new long[] { start * 1000L, end * 1000L };
    }

    static boolean open(Entry entry, long now)
    {
        long[] bounds = window(entry);
        return now >= bounds[0] && now < bounds[1];
    }

    // A record lives on its one persistent owner. A changed pin is never
    // treated as an empty record. Replacement requires operator reconciliation.
    static String[] read(obj_id host, String key, Entry entry)
    {
        if (!runsOn(host) || !isObjectPersisted(host))
            throw new IllegalStateException("Outpost record requires its persistent owner");
        if (!hasObjVar(host, key))
            return new String[0];
        String[] data = getStringArrayObjVar(host, key);
        if (data == null || data.length < 3 || !entry.id.equals(data[0]) || !entry.fingerprint.equals(data[1]))
            throw new IllegalStateException("Outpost record unavailable or pinned to another release");
        for (String row : data)
            if (row == null || row.isEmpty())
                throw new IllegalStateException("Outpost record is incomplete");
        return Arrays.copyOfRange(data, 2, data.length);
    }

    static void save(obj_id host, String key, Entry entry, String... rows)
    {
        if (!runsOn(host) || !isObjectPersisted(host) || rows.length == 0)
            throw new IllegalStateException("Missing Outpost owner or record");
        String[] data = new String[2 + rows.length];
        data[0] = entry.id;
        data[1] = entry.fingerprint;
        System.arraycopy(rows, 0, data, 2, rows.length);
        if (!setObjVar(host, key, data))
            throw new IllegalStateException("Outpost record write rejected");
    }

    /** Gate the existing body at a server-owned creation or fitting checkpoint. */
    public static boolean avatar(String id, obj_id player) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.avatar/1");
        if (!runsOn(player) || !playerHere(player) || !exact(e, "migration", "preserve")
            || !exact(e, "species", utils.getPlayerSpeciesName(getSpecies(player)))
            || !exact(e, "body", getTemplateName(player))
            || !exact(e, "rig", getSharedObjectTemplateName(player))
            || !contains(e.list("starts"), getSkillTemplate(player)))
            return false;
        for (String rule : e.list("morphs"))
        {
            String[] morph = parts(rule, "=", 2);
            String[] bounds = parts(morph[1], "\\.\\.", 2);
            int low = Integer.parseInt(bounds[0]);
            int high = Integer.parseInt(bounds[1]);
            custom_var raw = getCustomVarByName(player, morph[0]);
            if (!(raw instanceof ranged_int_custom_var) || raw.getTypeId() != custom_var.RANGED_INT_TYPE)
                return false;
            ranged_int_custom_var value = (ranged_int_custom_var)raw;
            if (low < value.getMinRangeInclusive() || high > value.getMaxRangeInclusive()
                || value.getValue() < low || value.getValue() > high)
                return false;
        }
        for (String rule : e.list("wearables"))
        {
            String[] fit = parts(rule, "=", 2);
            obj_id item = getObjectInSlot(player, fit[0]);
            if (!isIdNull(item) && (!live(item) || !fit[1].equals(getTemplateName(item))))
                return false;
        }
        return true;
    }

    /** Only completed collection slots count. The terminal collection bit is its own receipt. */
    public static boolean progression(String id, obj_id player) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.progression/1");
        String unlock = e.value("unlock");
        if (!runsOn(player) || !playerHere(player) || !exact(e, "scope", "character")
            || getCollectionSlotMaxValue(unlock) != 0)
            return false;
        if (hasCompletedCollectionSlot(player, unlock))
            return true;
        Set<String> observed = new HashSet<>();
        for (String prerequisite : e.list("requires"))
            if (!observed.add(prerequisite) || unlock.equals(prerequisite) || getCollectionSlotMaxValue(prerequisite) < 0
                || !hasCompletedCollectionSlot(player, prerequisite))
                return false;
        int completed = 0;
        for (String slot : e.list("events"))
        {
            if (unlock.equals(slot) || !observed.add(slot) || getCollectionSlotMaxValue(slot) < 0)
                return false;
            if (hasCompletedCollectionSlot(player, slot))
                ++completed;
        }
        int cap = e.integer("cap");
        return cap > 0 && completed >= cap && hasCompletedCollectionSlotPrereq(player, unlock)
            && getCollectionSlotValue(player, unlock) == 0
            && modifyCollectionSlotValue(player, unlock, 1)
            && hasCompletedCollectionSlot(player, unlock);
    }

    /** Accept a known single-target combat command into the normal player queue. */
    public static boolean ability(String id, obj_id player, obj_id target) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.ability/1");
        String action = e.value("action");
        if (!runsOn(player) || !playerHere(player) || isSpaceScene() || !live(target) || player.equals(target)
            || !isMob(target) || isDead(target) || isIncapacitated(target) || isInvulnerable(target)
            || !exact(e, "behavior", "combat-command") || !exact(e, "cost", "engine")
            || !exact(e, "cue", "engine") || !exact(e, "target", "hostile")
            || !hasSkill(player, e.value("skill")) || !hasCommand(player, action)
            || !action.equals(combat.getBestAction(player, action))
            || (!isPlayer(target) && (!isNpcCreature(target) || pet_lib.isPet(target) || isIdValid(getMaster(target))))
            || !contains(e.list("modes"), isPlayer(target) ? "pvp" : "pve")
            || !pvpCanAttack(player, target))
            return false;
        combat_engine.combat_data attack = combat_engine.getCombatData(action);
        int command = getStringCrc(action.toLowerCase(Locale.ROOT));
        int reach = e.integer("range");
        if (attack == null || attack.commandType != combat.RIGHT_CLICK_SPECIAL || attack.attackType != combat.SINGLE_TARGET
            || attack.validTarget != combat.VALID_TARGET_STANDARD || attack.ignore_distance != 0
            || (attack.pvp_only != 0 && !isPlayer(target)) || !e.value("cooldown").equals(attack.cooldownGroup)
            || !(attack.cooldownTime > 0) || !Float.isFinite(attack.cooldownTime)
            || !(getCommandMaxRange(command) >= reach) || !nearby(player, target, reach))
            return false;
        // As in combat.canPerformAction, with an explicit guard on the weapon cache.
        obj_id current = getCurrentWeapon(player);
        combat_engine.weapon_data weapon = live(current) ? weapons.getNewWeaponData(current) : null;
        if (weapon == null || !current.equals(weapon.id) || weapon.weaponType < 0
            || weapon.weaponType >= combat.weaponTypeToBitValueMap.length
            || !combat.canUseWeaponWithAbility(player, weapon, attack, false)
            || !combat.canDrainCombatActionAttributes(player, combat.getActionCost(player, weapon, attack)))
            return false;
        return queueCommand(player, command, target, "", COMMAND_PRIORITY_DEFAULT);
    }
}
