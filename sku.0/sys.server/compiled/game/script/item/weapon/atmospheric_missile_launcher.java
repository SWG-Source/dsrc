package script.item.weapon;

import script.*;
import script.library.*;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.Vector;

public class atmospheric_missile_launcher extends script.base_script
{
    public static final String TEMPLATE = "object/tangible/item/ground_air_rocket.iff";
    public static final String ROOT = "atmosphericFlight.missileLauncher";
    public static final String AMMO = ROOT + ".ammo";
    public static final String AMMO_TYPE = ROOT + ".ammoType";
    public static final String DAMAGE_MIN = ROOT + ".damageMin";
    public static final String DAMAGE_MAX = ROOT + ".damageMax";
    public static final String REFIRE = ROOT + ".refire";
    public static final String COOLDOWN = ROOT + ".cooldownUntil";
    private static final String COOLDOWN_UTC = ROOT + ".cooldownUntilUtc";
    public static final String LOAD_LIST = ROOT + ".loadList";
    public static final String WARMUP = "atmosphericFlight.groundMissileWarmup";
    public static final float WARMUP_SECONDS = 2.5f;
    public static final float OVERLOAD_MULTIPLIER = 1.85f;

    public int OnAttach(obj_id self) throws InterruptedException
    {
        setObjVar(self, atmospheric_flight.OBJVAR_MISSILE_LAUNCHER, 1);
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        messageTo(self, "migrateLegacyLauncher", null, 2.0f, false);
        return SCRIPT_CONTINUE;
    }

    public int migrateLegacyLauncher(obj_id self, dictionary params) throws InterruptedException
    {
        if (TEMPLATE.equals(getTemplateName(self)) || isInSecureTrade(self))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id player = utils.getContainingPlayer(self);
        if (!isIdValid(player) || !isPlayer(player) || utils.hasScriptVar(player, WARMUP))
        {
            return SCRIPT_CONTINUE;
        }
        // Do not remove the old item until its replacement and ammunition are safe.
        obj_id inventory = utils.getInventoryContainer(player);
        obj_id replacement = static_item.createNewItemFunction("item_ground_air_launcher", inventory);
        if (!isIdValid(replacement))
        {
            return SCRIPT_CONTINUE;
        }
        // ROOT is an integer marker, not a list: copying it does not copy its children.
        String[] fields = { AMMO, AMMO_TYPE, DAMAGE_MIN, DAMAGE_MAX, REFIRE, COOLDOWN, COOLDOWN_UTC,
            faction_perk.VAR_FACTION, faction_perk.VAR_DECLARED };
        for (String field : fields)
        {
            if (hasObjVar(self, field) && !copyObjVar(self, replacement, field))
            {
                destroyObject(replacement);
                return SCRIPT_CONTINUE;
            }
        }
        if (hasScript(self, faction_perk.SCRIPT_FACTION_ITEM) &&
            attachScript(replacement, faction_perk.SCRIPT_FACTION_ITEM) != SCRIPT_CONTINUE)
        {
            destroyObject(replacement);
            return SCRIPT_CONTINUE;
        }
        if (getAmmo(replacement) != getAmmo(self) ||
            getIntObjVar(replacement, AMMO_TYPE) != getIntObjVar(self, AMMO_TYPE) ||
            getFloatObjVar(replacement, DAMAGE_MIN) != getFloatObjVar(self, DAMAGE_MIN) ||
            getFloatObjVar(replacement, DAMAGE_MAX) != getFloatObjVar(self, DAMAGE_MAX) ||
            getFloatObjVar(replacement, REFIRE) != getFloatObjVar(self, REFIRE) ||
            getIntObjVar(replacement, COOLDOWN) != getIntObjVar(self, COOLDOWN) ||
            !Objects.equals(getStringObjVar(replacement, COOLDOWN_UTC), getStringObjVar(self, COOLDOWN_UTC)) ||
            !destroyObject(self))
        {
            destroyObject(replacement);
            return SCRIPT_CONTINUE;
        }
        sendSystemMessageTestingOnly(player, "Your atmospheric launcher has been upgraded. Use the replacement in your inventory. Ammunition and cooldown are preserved.");
        return SCRIPT_CONTINUE;
    }

    private boolean isAvailable(obj_id self, obj_id player) throws InterruptedException
    {
        return isIdValid(player) && isPlayerConnected(player) && exists(self) && TEMPLATE.equals(getTemplateName(self)) &&
            !isInSecureTrade(self) && utils.isNestedWithin(self, utils.getInventoryContainer(player));
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (isAvailable(self, player))
        {
            String label = getAmmo(self) > 0 ? "Fire Missile" : "Load Missile Pack";
            mi.addRootMenu(menu_info_types.ITEM_USE, new string_id("", label));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.ITEM_USE || !isAvailable(self, player))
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
        if (!isAvailable(self, player))
        {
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
        return loadPack(self, player, packs[index]);
    }

    public int loadDroppedPack(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null)
        {
            return SCRIPT_CONTINUE;
        }
        return loadPack(self, params.getObjId("player"), params.getObjId("pack"));
    }

    private int loadPack(obj_id self, obj_id player, obj_id pack) throws InterruptedException
    {
        if (!isAvailable(self, player) || getAmmo(self) > 0)
        {
            return SCRIPT_CONTINUE;
        }
        if (!isIdValid(pack) || !exists(pack) || isInSecureTrade(pack) ||
            !utils.isNestedWithin(pack, utils.getInventoryContainer(player)) ||
            getGameObjectType(pack) != GOT_ship_component_missilepack || !isValidPack(pack))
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
        // Preserve an empty launcher's previous stats if assignment or consumption fails.
        String[] fields = { AMMO_TYPE, DAMAGE_MIN, DAMAGE_MAX, REFIRE, AMMO };
        obj_var[] previous = new obj_var[fields.length];
        for (int i = 0; i < fields.length; ++i)
        {
            previous[i] = getObjVar(self, fields[i]);
        }
        if (!setObjVar(self, AMMO_TYPE, ammoType) ||
            !setObjVar(self, DAMAGE_MIN, getFloatObjVar(pack, "fltMinDamage")) ||
            !setObjVar(self, DAMAGE_MAX, getFloatObjVar(pack, "fltMaxDamage")) ||
            !setObjVar(self, REFIRE, getFloatObjVar(pack, "fltRefireRate")) ||
            !setObjVar(self, AMMO, getCount(pack)) || !destroyObject(pack))
        {
            for (int i = 0; i < fields.length; ++i)
            {
                if (previous[i] == null)
                {
                    removeObjVar(self, fields[i]);
                }
                else if (previous[i].getData() instanceof Integer)
                {
                    setObjVar(self, fields[i], previous[i].getIntData());
                }
                else
                {
                    setObjVar(self, fields[i], previous[i].getFloatData());
                }
            }
            return SCRIPT_CONTINUE;
        }
        utils.removeScriptVar(self, LOAD_LIST);
        sendDirtyObjectMenuNotification(self);
        sendDirtyAttributesNotification(self);
        sendSystemMessageTestingOnly(player, "Missile pack loaded.");
        return SCRIPT_CONTINUE;
    }

    public void beginFire(obj_id self, obj_id player) throws InterruptedException
    {
        String launcherFailure = getLauncherFailure(self, player);
        if (launcherFailure != null)
        {
            sendSystemMessageTestingOnly(player, launcherFailure);
            return;
        }
        if (utils.hasScriptVar(player, WARMUP))
        {
            sendSystemMessageTestingOnly(player, "A shoulder-fired missile is already warming up.");
            return;
        }
        Instant now = Instant.now();
        int gameTime = getGameTime();
        if (isCooling(self, now, gameTime))
        {
            sendSystemMessageTestingOnly(player, "This launcher is still cooling down.");
            return;
        }
        if (countCoolingLaunchers(player, now, gameTime) >= 2)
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
        // Only the warm-up is shared. Refire is tracked separately on each item.
        sendCooldownGroupTimingOnly(player, getStringCrc("firegroundtoairmissile"), WARMUP_SECONDS);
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
        if (!isIdValid(player) || !self.equals(utils.getObjIdScriptVar(player, WARMUP)))
        {
            return SCRIPT_CONTINUE;
        }
        utils.removeScriptVar(player, WARMUP);
        String failure = getLauncherFailure(self, player);
        if (failure == null)
        {
            failure = atmospheric_flight.getGroundMissileTargetFailure(player, target, true);
        }
        if (failure != null)
        {
            sendSystemMessageTestingOnly(player, "Missile launch cancelled: " + failure);
            return SCRIPT_CONTINUE;
        }
        float refire = Math.max(0.1f, getFloatObjVar(self, REFIRE));
        int ammo = getAmmo(self) - 1;
        if (!setObjVar(self, AMMO, ammo))
        {
            sendSystemMessageTestingOnly(player, "Missile launch cancelled: unable to consume ammunition.");
            return SCRIPT_CONTINUE;
        }
        // Start at debit. Reloading an empty launcher cannot change this shot's expiry.
        Instant firedAt = Instant.now();
        // First representable instant at or after the full fractional interval.
        Instant readyAt = firedAt.plusNanos((long)Math.ceil(refire * 1_000_000_000.0));
        if (!setObjVar(self, COOLDOWN_UTC, readyAt.toString()))
        {
            setObjVar(self, AMMO, ammo + 1);
            sendSystemMessageTestingOnly(player, "Missile launch cancelled: unable to save launcher cooldown.");
            return SCRIPT_CONTINUE;
        }
        // Keep the whole-second field for older readers only.
        int seconds = (int)(readyAt.getEpochSecond() - firedAt.getEpochSecond());
        setObjVar(self, COOLDOWN, getGameTime() + seconds + (readyAt.getNano() == 0 ? 0 : 1));
        sendDirtyAttributesNotification(self);
        if (ammo == 0)
        {
            sendDirtyObjectMenuNotification(self);
        }
        float damage = rand(getFloatObjVar(self, DAMAGE_MIN), getFloatObjVar(self, DAMAGE_MAX)) * OVERLOAD_MULTIPLIER;
        playClientEffectObj(player, "clienteffect/combat_rocket_1_muz_flash.cef", player, "");
        dictionary impact = new dictionary();
        impact.put("attacker", player);
        impact.put("damage", damage);
        float flightTime = Math.max(0.25f, getDistance(player, target) / 200.0f);
        if (!createClientProjectileObjectToObject(player,
            "object/weapon/ranged/heavy/shared_atmospheric_missile_launcher.iff",
            player, "", target, "", 200.0f, flightTime + 1.0f, true, 255, 180, 80, 255))
        {
            CustomerServiceLog("atmospheric_flight", "GROUND_MISSILE_VISUAL_FAILED|ATTACKER:" + player + "|TARGET:" + target);
        }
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

    public String getLauncherFailure(obj_id self, obj_id player) throws InterruptedException
    {
        if (!isAvailable(self, player))
        {
            return "That shoulder-fired missile launcher is no longer available.";
        }
        if (getAmmo(self) < 1)
        {
            return "The shoulder-fired missile launcher is out of ammunition.";
        }
        int ammoType = getIntObjVar(self, AMMO_TYPE);
        if ((ammoType == 12 || ammoType == 13) && !hasSkill(player, "class_commando_phase4_master"))
        {
            return "Only a Commando may fire space-bomb ammunition.";
        }
        return null;
    }

    private boolean isCooling(obj_id item, Instant now, int gameTime) throws InterruptedException
    {
        String readyAt = getStringObjVar(item, COOLDOWN_UTC);
        if (readyAt != null)
        {
            try
            {
                return now.isBefore(Instant.parse(readyAt));
            }
            catch (DateTimeParseException e)
            {
                // A damaged timestamp must not block the entire inventory scan.
            }
        }
        // Items fired before this change have only the original game-time deadline.
        return hasObjVar(item, COOLDOWN) && getIntObjVar(item, COOLDOWN) > gameTime;
    }

    public int countCoolingLaunchers(obj_id player, int now) throws InterruptedException
    {
        return countCoolingLaunchers(player, Instant.now(), now);
    }

    private int countCoolingLaunchers(obj_id player, Instant now, int gameTime) throws InterruptedException
    {
        int count = 0;
        obj_id[] contents = getInventoryAndEquipment(player);
        if (contents != null)
        {
            for (obj_id item : contents)
            {
                if (hasObjVar(item, atmospheric_flight.OBJVAR_MISSILE_LAUNCHER) && isCooling(item, now, gameTime))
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
