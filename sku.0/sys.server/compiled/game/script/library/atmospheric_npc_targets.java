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
    public enum Rule { DENY, LAUNCHER, LAUNCHER_WITH_LOOT }

    private static void addRule(Map<String, Rule> rules, String key, String attack, String loot, String response)
    {
        if (key == null || key.trim().isEmpty())
            return;
        String id = key.trim().toLowerCase(java.util.Locale.ROOT);
        Rule rule = Rule.DENY;
        if (!rules.containsKey(id) && key.equals(id) && "1".equals(attack) && "launcher".equals(response))
        {
            if ("1".equals(loot))
                rule = Rule.LAUNCHER_WITH_LOOT;
            else if ("0".equals(loot))
                rule = Rule.LAUNCHER;
        }
        // An invalid/duplicate exact row must also block a broader group rule.
        rules.put(id, rule);
    }

    private static Map<String, Rule> loadRules() throws InterruptedException
    {
        Map<String, Rule> rules = new HashMap<>();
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

    private static Map<String, Rule> rules;

    // ai.ai may attach to a creature already in the world, before ai.soldier attaches.
    public static boolean needsSpawnCheck(obj_id npc) throws InterruptedException
    {
        if (!isInWorld(npc) || isPlayer(npc) || !ai_lib.isNpc(npc))
            return false;
        if (rules == null)
            rules = loadRules();
        return rules.getOrDefault(getCreatureName(npc), Rule.DENY) != Rule.DENY ||
            rules.containsKey("social:imperial") || rules.containsKey("social:rebel");
    }

    private static Rule lookup(obj_id npc, String name) throws InterruptedException
    {
        if (rules == null)
            rules = loadRules();
        Rule exact = rules.get(name);
        if (exact != null)
            return exact;
        if (!hasScript(npc, "ai.soldier") || (!rules.containsKey("social:imperial") && !rules.containsKey("social:rebel")))
            return Rule.DENY;
        String social = ai_lib.getSocialGroup(npc);
        return "imperial".equals(social) || "rebel".equals(social) ?
            rules.getOrDefault("social:" + social, Rule.DENY) : Rule.DENY;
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

    public static Rule resolve(obj_id npc) throws InterruptedException
    {
        if (!isIdValid(npc) || !exists(npc) || !isMob(npc) || isPlayer(npc) || !ai_lib.isNpc(npc))
            return Rule.DENY;
        String name = getCreatureName(npc);
        if (name == null || name.isEmpty() || atmospheric_target_practice.isRatType(name) ||
            name.contains("recruiter") || name.contains("vendor") || name.startsWith("restuss_") || name.startsWith("gcw_") || name.startsWith("quest_"))
            return Rule.DENY;
        Rule rule = lookup(npc, name);
        if (rule == Rule.DENY || isCreatureStatic(npc) || utils.hasScriptVar(npc, factions.IGNORE_PLAYER) ||
            !isInWorld(npc) || !isInWorldCell(npc) || isDead(npc) ||
            isIncapacitated(npc) || isInvulnerable(npc) || ai_lib.getDifficultyClass(npc) >= ai_lib.DIFFICULTY_BOSS ||
            isIdValid(getMaster(npc)) || isIdValid(getOwner(npc)) || isIdValid(getMountId(npc)) ||
            isIdValid(getRiderId(npc)) || vehicle.isVehicle(npc) || pet_lib.isPet(npc) || beast_lib.isBeast(npc) ||
            storyteller.isStorytellerNpc(npc) || hasObjVar(npc, "storytellerid") || utils.hasScriptVar(npc, "storytellerid") ||
            hasObjVar(npc, "quest.owner") || hasObjVar(npc, "combat.zeroXP") || hasObjVar(npc, trial.PARENT) ||
            hasObjVar(npc, "gcw_participation_flag") || !armed(npc))
            return Rule.DENY;
        int faction = pvpGetAlignedFaction(npc);
        if (faction != atmospheric_flight.FACTION_REBEL_HASH && faction != atmospheric_flight.FACTION_IMPERIAL_HASH)
            return Rule.DENY;
        String[] scripts = getScriptList(npc);
        if (scripts == null)
            return Rule.DENY;
        for (String script : scripts)
            if (script != null && protectedScript(script))
                return Rule.DENY;
        if (atmospheric_flight.isBattlefieldLocation(getWorldLocation(npc)) ||
            atmospheric_flight.isRestussAirspace(getWorldLocation(npc)))
            return Rule.DENY;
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
