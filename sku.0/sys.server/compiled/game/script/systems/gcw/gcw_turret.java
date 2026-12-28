package script.systems.gcw;

import script.*;
import script.library.*;

public class gcw_turret extends script.base_script
{
    public gcw_turret()
    {
    }
    public static final string_id SID_MNU_REPAIR = new string_id("sui", "mnu_repair");
    public static final string_id SID_MNU_DEFEND = new string_id("sui", "mnu_defend");
    // GU21.3/21.4 city defenses only. Thresholds and weights are project tuning.
    private static final float SCAN_SECONDS = 4.0f;
    private static final float CLOSE_RANGE = 65.0f;
    private static final float SLOW_SPEED = 5.0f;
    private static final float RUN_SPEED = 7.3f;
    private static final String PENDING = "invasionTurret.scanPending";
    private static final String COOLDOWNS = "invasionTurret.cooldowns";

    private static void scheduleScan(obj_id self) throws InterruptedException
    {
        if (atmospheric_flight.isEnabled() && !utils.hasScriptVar(self, PENDING) &&
            messageTo(self, "scanForInvasionShips", null, SCAN_SECONDS, false))
        {
            utils.setScriptVar(self, PENDING, true);
        }
    }

    private static boolean shouldFire(float distance, float speed, float radius) throws InterruptedException
    {
        if (speed < SLOW_SPEED || distance <= CLOSE_RANGE)
        {
            return true;
        }
        float size = radius / (radius + CLOSE_RANGE);
        float motion = RUN_SPEED / (RUN_SPEED + speed);
        float proximity = 1.0f - distance / atmospheric_flight.GROUND_TO_AIR_RANGE;
        return rand() < (size + motion + proximity) / 3.0f;
    }

    public int scanForInvasionShips(obj_id self, dictionary params) throws InterruptedException
    {
        utils.removeScriptVar(self, PENDING);
        if (!self.isAuthoritative() || !invasion_turret_combat.active(self))
        {
            return SCRIPT_CONTINUE;
        }
        scheduleScan(self);
        obj_id[] ships = getAllObjectsWithObjVar(getLocation(self), atmospheric_flight.GROUND_TO_AIR_RANGE, atmospheric_flight.OBJVAR_ACTIVE);
        dictionary previous = utils.getDictionaryScriptVar(self, COOLDOWNS);
        dictionary next = new dictionary();
        long now = System.currentTimeMillis();
        // Retain unexpired timers even when a ship briefly leaves range.
        if (previous != null)
        {
            for (Object key : previous.keySet())
            {
                if (previous.getLong(key) > now)
                {
                    next.put(key, previous.getLong(key));
                }
            }
        }
        if (ships != null)
        {
            for (obj_id ship : ships)
            {
                if (!isIdValid(ship) || next.containsKey(ship))
                {
                    continue;
                }
                float distance = invasion_turret_combat.targetRange(self, ship);
                if (distance < 0)
                {
                    continue;
                }
                float speed = Math.abs(getShipCurrentSpeed(ship));
                if (!shouldFire(distance, speed, getObjectCollisionRadius(ship)))
                {
                    continue;
                }
                boolean gunship = invasion_turret_combat.gunship(ship);
                dictionary shot = invasion_missile.roll(gunship);
                if (shot == null)
                {
                    continue;
                }
                shot.put("turret", self);
                shot.put("pilot", getPilotId(ship));
                if (messageTo(ship, "receiveInvasionMissile", shot, 0.0f, false))
                {
                    float refire = shot.getFloat("refire");
                    if (!gunship && speed > RUN_SPEED)
                    {
                        refire *= 2.0f;
                    }
                    next.put(ship, now + Math.round(refire * 1000));
                }
            }
        }
        if (next.isEmpty())
        {
            utils.removeScriptVar(self, COOLDOWNS);
        }
        else
        {
            utils.setScriptVar(self, COOLDOWNS, next);
        }
        return SCRIPT_CONTINUE;
    }

    private static boolean isGunTarget(obj_id self) throws InterruptedException
    {
        return self.isAuthoritative() && !hasScript(self, hq.SCRIPT_DEFENSE_OBJECT) && invasion_turret_combat.active(self);
    }

    private static void enableGunTarget(obj_id self) throws InterruptedException
    {
        // ProjectileManager uses this marker for selected turrets without a collision extent.
        if (isGunTarget(self) && !hasCondition(self, atmospheric_base_turret.CONDITION_ATMOSPHERIC_HQ_TURRET))
        {
            setCondition(self, atmospheric_base_turret.CONDITION_ATMOSPHERIC_HQ_TURRET);
            // Installation templates normally stream out at 256 m.
            updateNetworkTriggerVolume(self, atmospheric_target_practice.VISIBILITY_RANGE);
        }
    }

    public int OnAddedToWorld(obj_id self) throws InterruptedException
    {
        enableGunTarget(self);
        return SCRIPT_CONTINUE;
    }

    // GU21.3 uses the ship's effective faction, including helpers, even for a neutral ground pilot.
    public int OnShipWasHit(obj_id self, obj_id ship, int weaponIndex, boolean isMissile, int missileType,
        int targetedComponent, boolean fromPlayerAutoTurret, float x, float y, float z) throws InterruptedException
    {
        if (isMissile || !isGunTarget(self) || invasion_turret_combat.targetRange(self, ship) < 0)
        {
            return SCRIPT_CONTINUE;
        }
        obj_id shooter = atmospheric_flight.getAirToGroundShooter(ship, weaponIndex, fromPlayerAutoTurret);
        int slot = ship_chassis_slot_type.SCST_weapon_0 + weaponIndex;
        if (!isIdValid(shooter) || !exists(shooter) || !isShipSlotInstalled(ship, slot) || isShipComponentDisabled(ship, slot))
        {
            return SCRIPT_CONTINUE;
        }
        int weapon = getShipComponentCrc(ship, slot);
        if (getShipComponentDescriptorWeaponIsMissile(weapon) || getShipComponentDescriptorWeaponIsCountermeasure(weapon))
        {
            return SCRIPT_CONTINUE;
        }
        int damage = atmospheric_flight.getShipGunDamageAgainstGroundObject(ship, slot);
        int before = getHitpoints(self);
        if (damage > 0 && setHitpoints(self, Math.max(0, before - damage)))
        {
            int after = getHitpoints(self);
            if (after < before)
            {
                atmospheric_combat_feedback.reportGroundImpact(shooter, ship, self, before - after);
            }
            if (after == 0)
            {
                clearCondition(self, atmospheric_base_turret.CONDITION_ATMOSPHERIC_HQ_TURRET);
                advanced_turret.explodeTurret(self, shooter);
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        scheduleScan(self);
        enableGunTarget(self);
        return SCRIPT_CONTINUE;
    }

    public int OnAttach(obj_id self) throws InterruptedException
    {
        scheduleScan(self);
        enableGunTarget(self);
        setObjVar(self, gcw.GCW_TOOL_TEMPLATE_OBJVAR, "object/tangible/gcw/crafting_quest/gcw_turret_tool.iff");
        setObjVar(self, "questCallBack", 1);
        dictionary params = new dictionary();
        location loc = getLocation(self);
        params.put("particleLoc", loc);
        int playIconTime = getGameTime();
        params.put("iconMessageTime", playIconTime);
        utils.setScriptVar(self, "iconMessageTime", playIconTime);
        messageTo(self, "playQuestIcon", params, 1.0f, false);
        return SCRIPT_CONTINUE;
    }
    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] attribs) throws InterruptedException
    {
        if (!exists(self))
        {
            return SCRIPT_CONTINUE;
        }
        int idx = utils.getValidAttributeIndex(names);
        if (idx == -1)
        {
            return SCRIPT_CONTINUE;
        }
        int displayPower = utils.getIntScriptVar(self, "gcw.displayPower");
        if (displayPower > 0 && displayPower < 4)
        {
            String[] powerLevels = 
            {
                "Low Firepower",
                "Normal Firepower",
                "Maximum Firepower"
            };
            names[idx] = "turret_level";
            attribs[idx] = powerLevels[displayPower - 1];
            idx++;
        }
        names[idx] = "object_repaired";
        int repairCount = getIntObjVar(self, gcw.GCW_OBJECT_REPAIR_COUNT);
        if (repairCount > 0)
        {
            attribs[idx] = "" + repairCount + " out of " + gcw.REPAIR_COUNT_MAX;
        }
        else 
        {
            attribs[idx] = "Never Repaired";
        }
        idx++;
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (!utils.hasScriptVar(self, "faction"))
        {
            LOG("gcw_patrol_point", "no faction on turret obj");
            return SCRIPT_CONTINUE;
        }
        if (!factions.isPlayerSameGcwFactionAsSchedulerObject(player, self))
        {
            LOG("gcw_patrol_point", "faction invalid on turret obj");
            return SCRIPT_CONTINUE;
        }
        else 
        {
            if (utils.isProfession(player, utils.TRADER))
            {
                LOG("gcw_patrol_point", "player is trader");
                if (!gcw.canGcwObjectBeRepaired(self))
                {
                    LOG("gcw_patrol_point", "OnObjectMenuRequest no repair needed");
                    sendSystemMessage(player, gcw.SID_DOESNT_NEED_REPAIR);
                    return SCRIPT_CONTINUE;
                }
                if (!gcw.hasConstructionOrRepairTool(player, self))
                {
                    LOG("gcw_patrol_point", "OnObjectMenuRequest no resources");
                    gcw.playerSystemMessageResourceNeeded(player, self, false);
                    return SCRIPT_CONTINUE;
                }
                mi.addRootMenu(menu_info_types.SERVER_MENU1, SID_MNU_REPAIR);
            }
            else 
            {
                mi.addRootMenu(menu_info_types.SERVER_MENU2, SID_MNU_DEFEND);
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        LOG("gcw_patrol_point", "OnObjectMenuSelect");
        if (!isIdValid(player) || !exists(player) || isIncapacitated(player) || isDead(player) || factions.isOnLeave(player))
        {
            return SCRIPT_CONTINUE;
        }
        if (!utils.hasScriptVar(self, "faction"))
        {
            LOG("gcw_patrol_point", "no faction on patrol obj");
            return SCRIPT_CONTINUE;
        }
        int faction = utils.getIntScriptVar(self, "faction");
        if (faction < 0)
        {
            LOG("gcw_patrol_point", "faction invalid on patrol obj");
            return SCRIPT_CONTINUE;
        }
        if (item != menu_info_types.SERVER_MENU1 && item != menu_info_types.SERVER_MENU2)
        {
            return SCRIPT_CONTINUE;
        }
        if (!factions.isPlayerSameGcwFactionAsSchedulerObject(player, self))
        {
            LOG("gcw_patrol_point", "Wrong Faction");
            return SCRIPT_CONTINUE;
        }
        else 
        {
            if (item == menu_info_types.SERVER_MENU1)
            {
                if (utils.isProfession(player, utils.TRADER))
                {
                    LOG("gcw_patrol_point", "player is trader");
                    if (!gcw.canGcwObjectBeRepaired(self))
                    {
                        sendSystemMessage(player, gcw.SID_DOESNT_NEED_REPAIR);
                        return SCRIPT_CONTINUE;
                    }
                    if (!gcw.hasConstructionOrRepairTool(player, self))
                    {
                        gcw.playerSystemMessageResourceNeeded(player, self, false);
                        return SCRIPT_CONTINUE;
                    }
                    if (groundquests.isQuestActive(player, gcw.GCW_REPAIR_TURRET_QUEST))
                    {
                        if (gcw.useGcwObjectForQuest(player, self, gcw.GCW_REPAIR_TURRET_QUEST))
                        {
                            gcw.useConstructionOrRepairTool(player, self);
                        }
                        return SCRIPT_CONTINUE;
                    }
                    if (groundquests.hasCompletedQuest(player, gcw.GCW_REPAIR_TURRET_QUEST))
                    {
                        groundquests.clearQuest(player, gcw.GCW_REPAIR_TURRET_QUEST);
                    }
                    if (!groundquests.isQuestActive(player, gcw.GCW_REPAIR_TURRET_QUEST))
                    {
                        groundquests.grantQuest(player, gcw.GCW_REPAIR_TURRET_QUEST);
                    }
                }
            }
            else 
            {
                LOG("gcw_patrol_point", "OnObjectMenuSelect server menu 2");
                String questName = gcw.GCW_DEFEND_TURRET_REBEL;
                if (faction == factions.FACTION_FLAG_IMPERIAL)
                {
                    questName = gcw.GCW_DEFEND_TURRET_IMPERIAL;
                }
                if (groundquests.isQuestActive(player, questName))
                {
                    return SCRIPT_CONTINUE;
                }
                if (groundquests.hasCompletedQuest(player, questName))
                {
                    groundquests.clearQuest(player, questName);
                }
                if (!groundquests.isQuestActive(player, questName))
                {
                    setObjVar(player, "defend_target", self);
                    groundquests.grantQuest(player, questName);
                }
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnDestroy(obj_id self) throws InterruptedException
    {
        int faction = utils.getIntScriptVar(self, "faction");
        if (faction < 0)
        {
            return SCRIPT_CONTINUE;
        }
        if (faction == factions.FACTION_FLAG_IMPERIAL)
        {
            gcw.signalAllParticipantsForDamage(self, gcw.GCW_DESTROY_TURRET, gcw.GCW_IMP_DESTROY_TURRET_TASK, gcw.GCW_IMP_DESTROY_TURRET_SIGNAL);
        }
        else if (faction == factions.FACTION_FLAG_REBEL)
        {
            gcw.signalAllParticipantsForDamage(self, gcw.GCW_DESTROY_TURRET, gcw.GCW_REB_DESTROY_TURRET_TASK, gcw.GCW_REB_DESTROY_TURRET_SIGNAL);
        }
        return SCRIPT_CONTINUE;
    }
    public int playQuestIcon(obj_id self, dictionary params) throws InterruptedException
    {
        params.put("offset", 2.0f);
        gcw.playQuestIconHandler(self, params);
        return SCRIPT_CONTINUE;
    }
    public int handleQuestCallBack(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null)
        {
            return SCRIPT_CONTINUE;
        }
        if (!params.containsKey("questComplete"))
        {
            return SCRIPT_CONTINUE;
        }
        if (!params.containsKey("player"))
        {
            return SCRIPT_CONTINUE;
        }
        if (params.getBoolean("questComplete"))
        {
            obj_id player = params.getObjId("player");
            if (!isValidId(player))
            {
                return SCRIPT_CONTINUE;
            }
            trial.addNonInstanceFactionParticipant(player, self);
        }
        return SCRIPT_CONTINUE;
    }
}
