package script.item.tool;

import script.dictionary;
import script.library.callable;
import script.library.pet_lib;
import script.library.sui;
import script.library.utils;
import script.library.vehicle;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.string_id;

public class vehicle_lava_res_kit extends script.base_script
{
    private static final String PAGE = "lavaKit.page";
    private static final String TARGET = "lavaKit.vehicle";
    private static final String STF = "tool/customizer";

    private boolean hasKit(obj_id self, obj_id player) throws InterruptedException
    {
        return isIdValid(player) && !self.isBeingDestroyed()
                && utils.isNestedWithin(self, utils.getInventoryContainer(player));
    }

    private obj_id getDevice(obj_id player, obj_id target) throws InterruptedException
    {
        if (!isIdValid(target) || !vehicle.isDriveableVehicle(target))
        {
            sendSystemMessage(player, new string_id(STF, "lava_vehicle_only"));
            return null;
        }
        obj_id device = callable.getCallableCD(target);
        if (pet_lib.getMaster(target) != player || !isIdValid(device) || callable.getCDCallable(device) != target)
        {
            sendSystemMessage(player, new string_id(STF, "lava_must_be_owner"));
            return null;
        }
        if (hasObjVar(target, vehicle.VAR_LAVA_RESISTANCE) || hasObjVar(device, vehicle.VAR_LAVA_RESISTANCE)
                || dataTableGetFloat("datatables/terrain/creature_water_values.iff", getTemplateName(target), "lava_resistance") == 100.0f)
        {
            sendSystemMessage(player, new string_id(STF, "lava_already_resistant"));
            return null;
        }
        return device;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (hasKit(self, player))
        {
            menu.addRootMenuOrServerNotify(menu_info_types.ITEM_USE, new string_id("ui_radial", "item_use"));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.ITEM_USE || !hasKit(self, player))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id target = callable.getCallable(player, callable.CALLABLE_TYPE_RIDEABLE);
        if (isIdValid(getDevice(player, target)))
        {
            int page = sui.msgbox(self, player, "@tool/customizer:lava_yes_no_prompt",
                    sui.YES_NO, utils.getStringName(target), "confirmLavaResistance");
            if (page >= 0)
            {
                utils.setScriptVar(self, PAGE, page);
                utils.setScriptVar(self, TARGET, target);
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int confirmLavaResistance(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || !utils.hasScriptVar(self, PAGE)
                || utils.getIntScriptVar(self, PAGE) != params.getInt("pageId"))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id target = utils.getObjIdScriptVar(self, TARGET);
        utils.removeScriptVar(self, PAGE);
        utils.removeScriptVar(self, TARGET);
        obj_id player = sui.getPlayerId(params);
        if (!hasKit(self, player))
        {
            return SCRIPT_CONTINUE;
        }
        if (sui.getIntButtonPressed(params) != sui.BP_OK
                || target != callable.getCallable(player, callable.CALLABLE_TYPE_RIDEABLE))
        {
            sendSystemMessage(player, new string_id(STF, "lava_prose_cancelled"));
            return SCRIPT_CONTINUE;
        }
        obj_id device = getDevice(player, target);
        if (!isIdValid(device) || !setObjVar(device, vehicle.VAR_LAVA_RESISTANCE, 1))
        {
            return SCRIPT_CONTINUE;
        }
        // The called vehicle is recreated from its control device on each call.
        if (!setObjVar(target, vehicle.VAR_LAVA_RESISTANCE, 1) || !destroyObject(self))
        {
            removeObjVar(device, vehicle.VAR_LAVA_RESISTANCE);
            removeObjVar(target, vehicle.VAR_LAVA_RESISTANCE);
            return SCRIPT_CONTINUE;
        }
        sendSystemMessage(player, new string_id(STF, "lava_prose_complete"));
        return SCRIPT_CONTINUE;
    }
}
