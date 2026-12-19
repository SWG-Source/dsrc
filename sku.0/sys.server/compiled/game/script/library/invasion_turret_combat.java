package script.library;

import script.dictionary;
import script.obj_id;

public class invasion_turret_combat extends script.base_script
{
    private static final String INCOMING = "invasionTurret.incoming";
    private static final String SEQUENCE = "invasionTurret.sequence";
    private static final String MISSILES = "datatables/space/missiles.iff";
    private static final String PROJECTILE = "object/weapon/ranged/heavy/shared_atmospheric_missile_launcher.iff";

    public static void clearIncoming(obj_id ship) throws InterruptedException
    {
        // Keep the sequence so a queued impact from a prior flight cannot consume a new shot.
        utils.removeScriptVar(ship, INCOMING);
    }

    public static boolean active(obj_id turret) throws InterruptedException
    {
        return !isSpaceScene() && atmospheric_flight.isEnabled() && isIdValid(turret) &&
            exists(turret) && isInWorld(turret) && !isInvulnerable(turret) && getHitpoints(turret) > 0 &&
            hasScript(turret, "systems.gcw.gcw_turret") && hasScript(turret, "systems.turret.advanced_turret_ai") &&
            !hasObjVar(turret, hq.VAR_DEFENSE_PARENT);
    }

    public static boolean gunship(obj_id ship) throws InterruptedException
    {
        String chassis = getShipChassisType(ship);
        return "player_gunship_imperial".equals(chassis) || "player_gunship_neutral".equals(chassis) ||
            "player_gunship_rebel".equals(chassis);
    }

    // Space faction includes PvE pilots and helpers even when the ground PvP faction is neutral.
    public static float targetRange(obj_id turret, obj_id ship) throws InterruptedException
    {
        if (!isIdValid(ship) || !exists(ship) || !isInWorld(ship) || !atmospheric_flight.isAtmosphericShip(ship) ||
            !space_utils.isPlayerControlledShip(ship) || isInvulnerable(ship) || hasObjVar(ship, "intInvincible") ||
            hasObjVar(ship, "intNoPlayerDamage") || space_combat.hasDeathFlags(ship))
        {
            return -1.0f;
        }
        obj_id pilot = getPilotId(ship);
        if (!isIdValid(pilot) || !exists(pilot) || !isPlayer(pilot))
        {
            return -1.0f;
        }
        int side = shipGetSpaceFaction(ship);
        String defense = getStringObjVar(turret, advanced_turret.FACTION);
        if (!(("Imperial".equals(defense) && side == atmospheric_flight.FACTION_REBEL_HASH) ||
              ("Rebel".equals(defense) && side == atmospheric_flight.FACTION_IMPERIAL_HASH)))
        {
            return -1.0f;
        }
        float distance = getDistance(getLocation(turret), getLocation(ship));
        return distance >= 0 && distance <= atmospheric_flight.GROUND_TO_AIR_RANGE && canSee(turret, ship) ? distance : -1.0f;
    }

    private static boolean valid(obj_id ship, dictionary shot) throws InterruptedException
    {
        return shot != null && ship.isAuthoritative() && active(shot.getObjId("turret")) &&
            getPilotId(ship) == shot.getObjId("pilot") && targetRange(shot.getObjId("turret"), ship) >= 0;
    }

    // Native space missiles require a ship attacker. Track each city projectile on the defending ship instead.
    public static void receive(obj_id ship, dictionary shot) throws InterruptedException
    {
        if (!valid(ship, shot))
        {
            return;
        }
        int type = shot.getInt("type");
        if (type < 0 || type > 13 || (type >= 12 && !gunship(ship)))
        {
            return;
        }
        int row = dataTableSearchColumnForInt(type, "missile_type_id", MISSILES);
        dictionary missile = row < 0 ? null : dataTableGetRow(MISSILES, row);
        if (missile == null || missile.getFloat("server_speed") <= 0)
        {
            return;
        }
        obj_id turret = shot.getObjId("turret");
        obj_id pilot = shot.getObjId("pilot");
        float speed = missile.getFloat("server_speed");
        float flight = Math.max(missile.getFloat("min_time"), getDistance(getLocation(turret), getLocation(ship)) / speed);
        if (flight > missile.getFloat("max_time"))
        {
            return;
        }
        int id = utils.getIntScriptVar(ship, SEQUENCE) + 1;
        dictionary token = new dictionary();
        token.put("id", id);
        if (!messageTo(ship, "resolveInvasionMissile", token, flight, false))
        {
            return;
        }
        utils.setScriptVar(ship, SEQUENCE, id);
        dictionary incoming = utils.getDictionaryScriptVar(ship, INCOMING);
        if (incoming == null)
        {
            incoming = new dictionary();
        }
        shot.put("arrival", System.currentTimeMillis() + Math.round(flight * 1000));
        shot.put("difficulty", missile.getInt("countermeasure_difficulty"));
        shot.put("hit", missile.getString("hit_effect"));
        shot.put("intercept", missile.getString("countermeasure_effect"));
        incoming.put(String.valueOf(id), shot);
        utils.setScriptVar(ship, INCOMING, incoming);
        play2dNonLoopingSound(pilot, "sound/cbt_msl_alarm_incoming.snd");
        playClientEffectObj(pilot, missile.getString("fire_effect"), turret, "");
        createClientProjectileObjectToObject(pilot, PROJECTILE, turret, "", ship, "", speed, flight + 1.0f, true, 255, 180, 80, 255);
    }

    public static void countermeasure(obj_id ship, int slot) throws InterruptedException
    {
        dictionary incoming = utils.getDictionaryScriptVar(ship, INCOMING);
        if (incoming == null || incoming.isEmpty())
        {
            return;
        }
        Object first = null;
        for (Object key : incoming.keySet())
        {
            if (first == null || incoming.getDictionary(key).getLong("arrival") < incoming.getDictionary(first).getLong("arrival"))
            {
                first = key;
            }
        }
        dictionary shot = incoming.getDictionary(first);
        float defense = rand(getShipWeaponDamageMinimum(ship, slot), getShipWeaponDamageMaximum(ship, slot));
        if (defense > shot.getInt("difficulty"))
        {
            incoming.remove(first);
            utils.setScriptVar(ship, INCOMING, incoming);
            playClientEffectObj(getPilotId(ship), shot.getString("intercept"), ship, "");
        }
    }

    public static void resolve(obj_id ship, dictionary token) throws InterruptedException
    {
        dictionary incoming = utils.getDictionaryScriptVar(ship, INCOMING);
        if (token == null || incoming == null)
        {
            return;
        }
        dictionary shot = (dictionary)incoming.remove(String.valueOf(token.getInt("id")));
        utils.setScriptVar(ship, INCOMING, incoming);
        if (valid(ship, shot))
        {
            atmospheric_combat_feedback.applyShipImpact(shot.getObjId("turret"), ship, shot.getFloat("damage"),
                atmospheric_combat_feedback.TURRET_IMPACT, shot.getFloat("shield"), shot.getFloat("armor"));
            playClientEffectObj(getPilotId(ship), shot.getString("hit"), ship, "");
        }
    }
}
