package script.library;

import script.obj_id;

import java.util.HashMap;
import java.util.Map;

// Server-owned opt-in for ordinary armed NPCs. Existing encounters own their own rules.
public class atmospheric_npc_targets extends script.base_script
{
    private static final String TABLE = "datatables/space/atmospheric_npc_targets.iff";
    public static final String NO_LOOT = "atmosphericFlight.npcNoLoot";
    private static final String LOOT_SHOOTER = "atmosphericFlight.npcLootShooter";
    // The game script loader cannot resolve nested enum classes.
    public static final int DENY = 0, LAUNCHER = 1, LAUNCHER_WITH_LOOT = 2;

    private static void addRule(Map<String, Integer> rules, String key, String attack, String loot, String response)
    {
        if (key == null || key.trim().isEmpty())
            return;
        String id = key.trim().toLowerCase(java.util.Locale.ROOT);
        int rule = DENY;
        if (!rules.containsKey(id) && key.equals(id) && "1".equals(attack) && "launcher".equals(response))
        {
            if ("1".equals(loot))
                rule = LAUNCHER_WITH_LOOT;
            else if ("0".equals(loot))
                rule = LAUNCHER;
        }
        // An invalid/duplicate exact row must also block a broader group rule.
        rules.put(id, rule);
    }

    private static Map<String, Integer> loadRules() throws InterruptedException
    {
        Map<String, Integer> rules = new HashMap<>();
        if (dataTableOpen(TABLE) && dataTableHasColumn(TABLE, "npc_id") &&
            dataTableHasColumn(TABLE, "can_attack") && dataTableHasColumn(TABLE, "can_drop_loot") &&
            dataTableHasColumn(TABLE, "response"))
        {
            int rows = dataTableGetNumRows(TABLE);
            for (int i = 0; i < rows; ++i)
                addRule(rules, dataTableGetString(TABLE, i, "npc_id"), dataTableGetString(TABLE, i, "can_attack"),
                    dataTableGetString(TABLE, i, "can_drop_loot"), dataTableGetString(TABLE, i, "response"));
        }
        return rules;
    }

    private static Map<String, Integer> rules;

    // ai.ai may attach to a creature already in the world, before ai.soldier attaches.
    public static boolean needsSpawnCheck(obj_id npc) throws InterruptedException
    {
        if (!isInWorld(npc) || isPlayer(npc) || !ai_lib.isNpc(npc))
            return false;
        if (rules == null)
            rules = loadRules();
        return rules.getOrDefault(getCreatureName(npc), DENY) != DENY ||
            rules.containsKey("social:imperial") || rules.containsKey("social:rebel");
    }

    private static int lookup(obj_id npc, String name) throws InterruptedException
    {
        if (rules == null)
            rules = loadRules();
        Integer exact = rules.get(name);
        if (exact != null)
            return exact;
        if (!hasScript(npc, "ai.soldier") || (!rules.containsKey("social:imperial") && !rules.containsKey("social:rebel")))
            return DENY;
        String social = ai_lib.getSocialGroup(npc);
        return "imperial".equals(social) || "rebel".equals(social) ?
            rules.getOrDefault("social:" + social, DENY) : DENY;
    }

    private static boolean protectedScript(String script)
    {
        return script.startsWith("theme_park.") || script.startsWith("conversation.") ||
            script.startsWith("quest.") || script.startsWith("systems.quest.") || (script.startsWith("systems.gcw.") &&
            !script.equals("systems.gcw.gcw_atmospheric_target")) ||
            script.startsWith("systems.battlefield.") || script.startsWith("systems.missions.") ||
            script.startsWith("npc.vendor.") || script.startsWith("npc.faction_recruiter");
    }

    private static boolean armed(obj_id npc) throws InterruptedException
    {
        obj_id weapon = aiHasPrimaryWeapon(npc) ? aiGetPrimaryWeapon(npc) : null;
        if (!isIdValid(weapon))
            weapon = getCurrentWeapon(npc);
        return isIdValid(weapon) && exists(weapon) && !isDefaultWeapon(weapon) && combat.isRangedWeapon(weapon);
    }

    public static int resolve(obj_id npc) throws InterruptedException
    {
        if (!isIdValid(npc) || !exists(npc) || !isMob(npc) || isPlayer(npc) || !ai_lib.isNpc(npc))
            return DENY;
        String name = getCreatureName(npc);
        if (name == null || name.isEmpty() || atmospheric_target_practice.isRatType(name) ||
            name.contains("recruiter") || name.contains("vendor") || name.startsWith("restuss_") || name.startsWith("gcw_") || name.startsWith("quest_"))
            return DENY;
        int rule = lookup(npc, name);
        if (rule == DENY || isCreatureStatic(npc) || utils.hasScriptVar(npc, factions.IGNORE_PLAYER) ||
            !isInWorld(npc) || !isInWorldCell(npc) || isDead(npc) ||
            isIncapacitated(npc) || isInvulnerable(npc) || ai_lib.getDifficultyClass(npc) >= ai_lib.DIFFICULTY_BOSS ||
            isIdValid(getMaster(npc)) || isIdValid(getOwner(npc)) || isIdValid(getMountId(npc)) ||
            isIdValid(getRiderId(npc)) || vehicle.isVehicle(npc) || pet_lib.isPet(npc) || beast_lib.isBeast(npc) ||
            storyteller.isStorytellerNpc(npc) || hasObjVar(npc, "storytellerid") || utils.hasScriptVar(npc, "storytellerid") ||
            hasObjVar(npc, "quest.owner") || hasObjVar(npc, "combat.zeroXP") || hasObjVar(npc, trial.PARENT) ||
            hasObjVar(npc, "gcw_participation_flag") || !armed(npc))
            return DENY;
        int faction = pvpGetAlignedFaction(npc);
        if (faction != atmospheric_flight.FACTION_REBEL_HASH && faction != atmospheric_flight.FACTION_IMPERIAL_HASH)
            return DENY;
        String[] scripts = getScriptList(npc);
        if (scripts == null)
            return DENY;
        for (String script : scripts)
            if (script != null && protectedScript(script))
                return DENY;
        if (atmospheric_flight.isBattlefieldLocation(getWorldLocation(npc)) ||
            atmospheric_flight.isRestussAirspace(getWorldLocation(npc)))
            return DENY;
        return rule;
    }

    // Called only on incapacitation during the verified, synchronous ship damage callback.
    public static void recordKill(obj_id npc, obj_id shooter, boolean loot) throws InterruptedException
    {
        if (loot)
            utils.setScriptVar(npc, LOOT_SHOOTER, shooter);
        else
            setObjVar(npc, NO_LOOT, 1);
    }

    public static boolean lootContributor(obj_id target, obj_id player) throws InterruptedException
    {
        return isIdValid(player) && utils.getObjIdScriptVar(target, LOOT_SHOOTER) == player;
    }
}
