package script.library;

import script.dictionary;
import script.obj_id;
import script.prose_package;
import script.string_id;

public class atmospheric_combat_feedback extends script.base_script
{
    public static final string_id TURRET_IMPACT = new string_id("atmospheric_combat", "turret_impact");
    public static final string_id LAUNCHER_IMPACT = new string_id("atmospheric_combat", "launcher_impact");
    private static final string_id LAUNCHER_OUTGOING = new string_id("atmospheric_combat", "launcher_impact_outgoing");
    private static final string_id GROUND_IMPACT = new string_id("atmospheric_combat", "rat_impact");

    public static void applyShipImpact(obj_id attacker, obj_id ship, float damage, string_id message) throws InterruptedException
    {
        obj_id pilot = getPilotId(ship);
        float[] before = getShipDamageState(ship);
        space_pilot_command.doNormalDamage(attacker, ship, damage);
        float[] after = getShipDamageState(ship);
        int shields = Math.round(Math.max(0.0f, before[0] - after[0]));
        int components = Math.round(Math.max(0.0f, before[1] - after[1]));
        int chassis = Math.round(Math.max(0.0f, before[2] - after[2]));
        String details = components + " armor/components, " + chassis + " chassis";
        if (isIdValid(pilot))
        {
            combat.sendCombatSpamMessageProse(pilot, prose.getPackage(message, attacker, ship, details, shields));
        }
        if (isPlayer(attacker) && attacker != pilot)
        {
            combat.sendCombatSpamMessageProse(attacker, prose.getPackage(LAUNCHER_OUTGOING, attacker, ship, details, shields));
        }
        CustomerServiceLog("atmospheric_flight", "ATMOSPHERIC_IMPACT|SHIP:" + ship + "|ATTACKER:" + attacker +
            "|SHIELDS:" + shields + "|COMPONENTS:" + components + "|CHASSIS:" + chassis);
    }

    public static void reportGroundImpact(obj_id shooter, obj_id ship, obj_id target, int healthDamage) throws InterruptedException
    {
        if (healthDamage <= 0 || !isIdValid(shooter) || !exists(shooter))
            return;

        // performCombatSpam requires the shooter to be authoritative, even on a distant hit.
        if (!shooter.isAuthoritative())
        {
            dictionary data = new dictionary();
            data.put("ship", ship);
            data.put("target", target);
            data.put("damage", healthDamage);
            messageTo(shooter, "reportAtmosphericGroundHit", data, 0.0f, false);
            return;
        }
        // Resolve static objective names while the object is still available. The pilot
        // may have flown out of visibility by the time the client renders the hit.
        string_id name = isIdValid(target) && exists(target) && !isMob(target) ? getNameStringId(target) : null;
        boolean named = name != null && !name.getTable().isEmpty() && !name.getAsciiId().isEmpty();
        prose_package line = prose.getPackage(GROUND_IMPACT, ship, named ? null : target, healthDamage);
        if (named)
            prose.setTT(line, name);
        combat.sendCombatSpamMessageProse(shooter, target, line, true, false, false, COMBAT_RESULT_HIT);
        if ("true".equalsIgnoreCase(getConfigSetting("GameServer", "atmosphericBaseTurretReturnFireDiagnostics")))
            System.out.println("GCW_COMBAT_CHAT shooter=" + shooter + " ship=" + ship + " target=" + target + " damage=" + healthDamage + " named=" + named);
    }

    private static float[] getShipDamageState(obj_id ship) throws InterruptedException
    {
        float components = 0.0f;
        int[] slots = getShipChassisSlots(ship);
        if (slots != null)
        {
            for (int slot : slots)
            {
                if (isShipSlotInstalled(ship, slot))
                {
                    components += Math.max(0.0f, getShipComponentArmorHitpointsCurrent(ship, slot));
                    components += Math.max(0.0f, getShipComponentHitpointsCurrent(ship, slot));
                }
            }
        }
        return new float[] {
            Math.max(0.0f, getShipShieldHitpointsFrontCurrent(ship)) + Math.max(0.0f, getShipShieldHitpointsBackCurrent(ship)),
            components,
            Math.max(0.0f, getShipCurrentChassisHitPoints(ship))
        };
    }
}
