package script.item.event;

import script.*;
import script.library.final_piece;
import script.library.static_item;
import script.library.utils;

import java.util.ArrayList;

public class seventh_anniversary extends script.base_script
{
    private static final String BOX = "item_year_seven_gift_box_yr_0";
    private static final String[] GIFTS = {
        "item_theed_arch_02",
        "item_corellian_corvette",
        "item_schematic_kashyyyk_treehouse",
        "item_schematic_vehicle_lava_res_kit",
        "item_schematic_duel_recording_terminal",
        "item_schematic_portable_bazaar_terminal",
        "item_schematic_portable_space_terminal"
    };

    public static void grantLoginGifts(obj_id player) throws InterruptedException
    {
        String stage = getConfigSetting("Custom", "seventhAnniversaryStage");
        if (stage == null || "off".equalsIgnoreCase(stage))
        {
            return;
        }
        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(inventory))
        {
            return;
        }
        ArrayList<obj_id> received = new ArrayList<>();
        for (int year = 1; year <= GIFTS.length; year++)
        {
            String flag = "publish_gifts.seventh_anniversary_0" + year;
            if (("all".equalsIgnoreCase(stage) || Integer.toString(year).equals(stage)) && !hasObjVar(player, flag))
            {
                obj_id box = static_item.createNewItemFunction(BOX + year, inventory);
                if (isIdValid(box))
                {
                    if (setObjVar(player, flag, 1))
                    {
                        received.add(box);
                    }
                    else
                    {
                        destroyObject(box);
                    }
                }
            }
        }
        if (!received.isEmpty())
        {
            showLootBox(player, received.toArray(new obj_id[0]));
        }
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (!self.isBeingDestroyed() && utils.isNestedWithin(self, utils.getInventoryContainer(player)))
        {
            menu.addRootMenuOrServerNotify(menu_info_types.ITEM_USE, new string_id("spam", "open_crate"));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int action) throws InterruptedException
    {
        obj_id inventory = utils.getInventoryContainer(player);
        if (action != menu_info_types.ITEM_USE || self.isBeingDestroyed() || !utils.isNestedWithin(self, inventory))
        {
            return SCRIPT_CONTINUE;
        }
        // A traded box retains its original contents even after its login stage closes.
        String box = getStaticItemName(self);
        for (int year = 1; year <= GIFTS.length; year++)
        {
            if ((BOX + year).equals(box))
            {
                open(self, player, inventory, year);
                break;
            }
        }
        return SCRIPT_CONTINUE;
    }

    private void open(obj_id box, obj_id player, obj_id inventory, int year) throws InterruptedException
    {
        // The box frees one space. The Year 7 holocron also holds a reward.
        if (getVolumeFree(inventory) < (year == 7 ? 2 : 1))
        {
            sendSystemMessage(player, new string_id("spam", "npc_vendor_player_inv_full"));
            return;
        }
        String giftName = GIFTS[year - 1];
        if (year == 1 && rand(1, 100) <= 10)
        {
            giftName = "item_theed_arch_01";
        }
        obj_id gift = static_item.createNewItemFunction(giftName, inventory);
        if (!isIdValid(gift))
        {
            return;
        }
        obj_id collectible = year == 7 ? final_piece.create(inventory)
                : static_item.createNewItemFunction("item_collection_seven_years_0" + year, inventory);
        if (!isIdValid(collectible) || !destroyObject(box))
        {
            destroyObject(gift);
            if (isIdValid(collectible))
            {
                destroyObject(collectible);
            }
            return;
        }
        showLootBox(player, new obj_id[] {collectible, gift});
    }
}
