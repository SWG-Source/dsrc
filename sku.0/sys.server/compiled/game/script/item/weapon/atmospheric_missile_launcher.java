package script.item.weapon;

import script.*;
import script.library.*;

import java.util.Vector;

public class atmospheric_missile_launcher extends script.base_script
{
    public static final String ROOT = "atmosphericFlight.missileLauncher";
    public static final String AMMO = ROOT + ".ammo";
    public static final String AMMO_TYPE = ROOT + ".ammoType";
    public static final String DAMAGE_MIN = ROOT + ".damageMin";
    public static final String DAMAGE_MAX = ROOT + ".damageMax";
    public static final String REFIRE = ROOT + ".refire";
    public static final String COOLDOWN = ROOT + ".cooldownUntil";
    public static final String LOAD_LIST = ROOT + ".loadList";
    public static final String WARMUP = "atmosphericFlight.groundMissileWarmup";
    public static final float WARMUP_SECONDS = 2.5f;
    public static final float OVERLOAD_MULTIPLIER = 1.85f;

    public int OnAttach(obj_id self) throws InterruptedException
    {
        setObjVar(self, atmospheric_flight.OBJVAR_MISSILE_LAUNCHER, 1);
        setName(self, "Shoulder-Fired Missile Launcher");
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (utils.isNestedWithin(self, player))
        {
            String label = getAmmo(self) > 0 ? "Fire Missile" : "Load Missile Pack";
            mi.addRootMenu(menu_info_types.ITEM_USE, new string_id("", label));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.ITEM_USE || !utils.isNestedWithin(self, player))
        {
            return SCRIPT_CONTINUE;
        }
        if (getAmmo(self) > 0)
        {
            beginFire(self, player);
        }
        else
        {
            showLoadMenu(self, player);
        }
        return SCRIPT_CONTINUE;
    }

    public int fireFromCommand(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params == null ? null : params.getObjId("player");
        if (!isIdValid(player) || !utils.isNestedWithin(self, player))
        {
            return SCRIPT_CONTINUE;
        }
        if (getObjectInSlot(player, "hold_r") != self)
        {
            sendSystemMessageTestingOnly(player, "Equip this shoulder-fired missile launcher before using /fireAtmosphericMissile.");
            return SCRIPT_CONTINUE;
        }
        if (getAmmo(self) < 1)
        {
            sendSystemMessageTestingOnly(player, "The equipped shoulder-fired missile launcher is out of ammunition.");
            return SCRIPT_CONTINUE;
        }
        beginFire(self, player);
        return SCRIPT_CONTINUE;
    }

    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] attribs) throws InterruptedException
    {
        int index = utils.getValidAttributeIndex(names);
        if (index < 0)
        {
            return SCRIPT_CONTINUE;
        }
        names[index] = "ammo_current";
        attribs[index++] = Integer.toString(getAmmo(self));
        if (index < names.length && hasObjVar(self, REFIRE))
        {
            names[index] = "refire_rate";
            attribs[index++] = Float.toString(getFloatObjVar(self, REFIRE));
        }
        if (index < names.length && hasObjVar(self, DAMAGE_MIN))
        {
            names[index] = "damage";
            attribs[index] = Math.round(getFloatObjVar(self, DAMAGE_MIN)) + " - " + Math.round(getFloatObjVar(self, DAMAGE_MAX));
        }
        return SCRIPT_CONTINUE;
    }

    public void showLoadMenu(obj_id self, obj_id player) throws InterruptedException
    {
        obj_id[] contents = getInventoryAndEquipment(player);
        Vector ids = new Vector();
        Vector labels = new Vector();
        if (contents != null)
        {
            for (obj_id item : contents)
            {
                if (item != self && getGameObjectType(item) == GOT_ship_component_missilepack && isValidPack(item))
                {
                    ids.add(item);
                    labels.add(getName(item) + " (" + getCount(item) + ")");
                }
            }
        }
        if (ids.size() == 0)
        {
            sendSystemMessageTestingOnly(player, "You do not have a compatible crafted missile pack.");
            return;
        }
        utils.setScriptVar(self, LOAD_LIST, (obj_id[])ids.toArray(new obj_id[ids.size()]));
        sui.listbox(self, player, "Select a crafted missile pack to load.", sui.OK_CANCEL,
            "Shoulder-Fired Missile Launcher", (String[])labels.toArray(new String[labels.size()]), "handleLoadPack", true, false);
    }

    public int handleLoadPack(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || params.isEmpty() || getAmmo(self) > 0 || !utils.hasScriptVar(self, LOAD_LIST))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id player = sui.getPlayerId(params);
        int index = sui.getListboxSelectedRow(params);
        obj_id[] packs = utils.getObjIdArrayScriptVar(self, LOAD_LIST);
        utils.removeScriptVar(self, LOAD_LIST);
        if (!isIdValid(player) || index < 0 || packs == null || index >= packs.length)
        {
            return SCRIPT_CONTINUE;
        }
        obj_id pack = packs[index];
        if (!exists(pack) || !utils.isNestedWithin(pack, player) || !isValidPack(pack))
        {
            sendSystemMessageTestingOnly(player, "That missile pack is no longer available.");
            return SCRIPT_CONTINUE;
        }
        int ammoType = getIntObjVar(pack, "weapon.intAmmoType");
        if ((ammoType == 12 || ammoType == 13) && !hasSkill(player, "class_commando_phase4_master"))
        {
            sendSystemMessageTestingOnly(player, "Only a Commando may load a space-bomb missile pack.");
            return SCRIPT_CONTINUE;
        }
        setObjVar(self, AMMO, getCount(pack));
        setObjVar(self, AMMO_TYPE, ammoType);
        setObjVar(self, DAMAGE_MIN, getFloatObjVar(pack, "fltMinDamage"));
        setObjVar(self, DAMAGE_MAX, getFloatObjVar(pack, "fltMaxDamage"));
        setObjVar(self, REFIRE, Math.max(0.1f, getFloatObjVar(pack, "fltRefireRate")));
        destroyObject(pack);
        sendSystemMessageTestingOnly(player, "Missile pack loaded.");
        return SCRIPT_CONTINUE;
    }

    public void beginFire(obj_id self, obj_id player) throws InterruptedException
    {
        if (utils.hasScriptVar(player, WARMUP))
        {
            sendSystemMessageTestingOnly(player, "A shoulder-fired missile is already warming up.");
            return;
        }
        int now = getGameTime();
        if (hasObjVar(self, COOLDOWN) && getIntObjVar(self, COOLDOWN) > now)
        {
            sendSystemMessageTestingOnly(player, "This launcher is still cooling down.");
            return;
        }
        if (countCoolingLaunchers(player, now) >= 2)
        {
            sendSystemMessageTestingOnly(player, "Two missile launchers are already cooling down.");
            return;
        }
        obj_id target = getLookAtTarget(player);
        String targetFailure = atmospheric_flight.getGroundMissileTargetFailure(player, target, true);
        if (targetFailure != null)
        {
            sendSystemMessageTestingOnly(player, targetFailure);
            return;
        }
        utils.setScriptVar(player, WARMUP, self);
        dictionary data = new dictionary();
        data.put("player", player);
        data.put("target", target);
        messageTo(self, "completeFire", data, WARMUP_SECONDS, false);
        sendSystemMessageTestingOnly(player, "Acquiring atmospheric target...");
    }

    public int completeFire(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params == null ? null : params.getObjId("player");
        obj_id target = params == null ? null : params.getObjId("target");
        if (isIdValid(player))
        {
            utils.removeScriptVar(player, WARMUP);
        }
        String targetFailure = isIdValid(player) ? atmospheric_flight.getGroundMissileTargetFailure(player, target, true) : "The firing player is no longer valid.";
        if (isIdValid(player) && !utils.isNestedWithin(self, player))
        {
            targetFailure = "The launcher is no longer in your inventory.";
        }
        else if (isIdValid(player) && getAmmo(self) < 1)
        {
            targetFailure = "The launcher is out of ammunition.";
        }
        if (targetFailure != null)
        {
            if (isIdValid(player))
            {
                sendSystemMessageTestingOnly(player, "Missile launch cancelled: " + targetFailure);
            }
            return SCRIPT_CONTINUE;
        }
        int ammo = getAmmo(self) - 1;
        setObjVar(self, AMMO, ammo);
        float refire = Math.max(0.1f, getFloatObjVar(self, REFIRE));
        setObjVar(self, COOLDOWN, getGameTime() + (int)Math.ceil(refire));
        float damage = rand(getFloatObjVar(self, DAMAGE_MIN), getFloatObjVar(self, DAMAGE_MAX)) * OVERLOAD_MULTIPLIER;
        playClientEffectObj(player, "clienteffect/combat_rocket_1_muz_flash.cef", player, "");
        dictionary impact = new dictionary();
        impact.put("attacker", player);
        impact.put("damage", damage);
        float flightTime = Math.max(0.25f, getDistance(player, target) / 200.0f);
        messageTo(target, "applyAtmosphericGroundMissile", impact, flightTime, false);
        sendSystemMessageTestingOnly(player, "Missile launched. " + ammo + " remaining.");
        return SCRIPT_CONTINUE;
    }

    public boolean isValidPack(obj_id pack) throws InterruptedException
    {
        return hasObjVar(pack, "weapon.intAmmoType") && hasObjVar(pack, "fltMinDamage") &&
            hasObjVar(pack, "fltMaxDamage") && hasObjVar(pack, "fltRefireRate") && getCount(pack) > 0 &&
            getFloatObjVar(pack, "fltMinDamage") >= 0.0f &&
            getFloatObjVar(pack, "fltMaxDamage") >= getFloatObjVar(pack, "fltMinDamage");
    }

    public int countCoolingLaunchers(obj_id player, int now) throws InterruptedException
    {
        int count = 0;
        obj_id[] contents = getInventoryAndEquipment(player);
        if (contents != null)
        {
            for (obj_id item : contents)
            {
                if (hasObjVar(item, atmospheric_flight.OBJVAR_MISSILE_LAUNCHER) &&
                    hasObjVar(item, COOLDOWN) && getIntObjVar(item, COOLDOWN) > now)
                {
                    ++count;
                }
            }
        }
        return count;
    }

    public int getAmmo(obj_id self) throws InterruptedException
    {
        return hasObjVar(self, AMMO) ? Math.max(0, getIntObjVar(self, AMMO)) : 0;
    }
}
