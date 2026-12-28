package script.theme_park.meatlump;

import script.dictionary;
import script.library.chat;
import script.library.holiday;
import script.library.static_item;
import script.library.township;
import script.library.utils;
import script.obj_id;
import script.string_id;

public class mtp_vendor extends script.base_script
{
    public mtp_vendor()
    {
    }
    public static final String VENDOR_TABLE_DIRECTORY = "datatables/item/vendor/";
    public static final String VENDOR_TABLE_OBJVAR = "item.vendor.vendor_table";
    public static final String VENDOR_CONTAINER_TEMPLATE = "object/tangible/container/vendor/npc_only.iff";
    public static final String OBJECT_FOR_SALE_CASH_COST = "item.object_for_sale.cash_cost";
    public static final String OBJECT_FOR_SALE_RESOURCE_COST = "item.object_for_sale.resource_cost";
    public static final String VENDOR_CONTAINER_LIST_OBJVAR = "item.vendor.container_list";
    private static final String TIMES_VENDOR = "mtp_corellia_times_vendor";
    static final String HUNT_ITEM = "eow_scavenger_collection_meatlump_lump";

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        messageTo(self, "handleInitializeVendor", null, 10, false);
        return SCRIPT_CONTINUE;
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        messageTo(self, "handleInitializeVendor", null, 10, false);
        return SCRIPT_CONTINUE;
    }
    public int handleInitializeVendor(obj_id self, dictionary params) throws InterruptedException
    {
        if (!hasObjVar(self, VENDOR_TABLE_OBJVAR))
        {
            return SCRIPT_CONTINUE;
        }
        String vendorTable = VENDOR_TABLE_DIRECTORY + getStringObjVar(self, VENDOR_TABLE_OBJVAR) + ".iff";
        obj_id[] containerList = new obj_id[10];
        obj_id vendorInventory = utils.getInventoryContainer(self);
        int numRowsInTable = dataTableGetNumRows(vendorTable);
        if (numRowsInTable < 1)
        {
            return SCRIPT_CONTINUE;
        }
        for (int i = 0; i < numRowsInTable; i++)
        {
            int reqClass = dataTableGetInt(vendorTable, i, "class");
            if (reqClass > -1 && reqClass < containerList.length && !isIdValid(containerList[reqClass]) && !exists(containerList[reqClass]))
            {
                containerList[reqClass] = createObjectInInventoryAllowOverload(VENDOR_CONTAINER_TEMPLATE, self);
            }
        }
        for (int row = 0; row < numRowsInTable; row++)
        {
            int reqClass = dataTableGetInt(vendorTable, row, "class");
            String item = dataTableGetString(vendorTable, row, "item");
            // The vendor outlives the holiday. Refresh its event preview when the shop opens.
            if (HUNT_ITEM.equals(item))
            {
                continue;
            }
            if (reqClass > -1 && reqClass < containerList.length)
            {
                for (int idx = 0; idx < containerList.length; idx++)
                {
                    if (isIdValid(containerList[idx]) && exists(containerList[idx]) && (reqClass == 0 || reqClass == idx))
                    {
                        addOffer(containerList[idx], vendorTable, row, item);
                    }
                }
            }
        }
        setObjVar(self, VENDOR_CONTAINER_LIST_OBJVAR, containerList);
        chat.chat(self, "I'm open for business");
        return SCRIPT_CONTINUE;
    }

    private void addOffer(obj_id container, String vendorTable, int row, String item) throws InterruptedException
    {
        obj_id preview = static_item.createNewItemFunction(item, container);
        if (!isIdValid(preview) || !exists(preview))
        {
            return;
        }
        setObjVar(preview, OBJECT_FOR_SALE_CASH_COST, dataTableGetInt(vendorTable, row, "cash"));
        setObjVar(preview, OBJECT_FOR_SALE_RESOURCE_COST, dataTableGetInt(vendorTable, row, "resourceAmount"));
        String script = dataTableGetString(vendorTable, row, "script");
        attachScript(preview, script != null && !script.isEmpty() ? script : township.MTP_OBJECT_FOR_SALE_SCRIPT);
    }

    private void refreshHuntOffer(obj_id self, obj_id container) throws InterruptedException
    {
        if (!TIMES_VENDOR.equals(getStringObjVar(self, VENDOR_TABLE_OBJVAR)))
        {
            return;
        }
        boolean active = holiday.isEndgameActive();
        obj_id[] offers = getContents(container);
        if (offers != null)
        {
            for (obj_id offer : offers)
            {
                if (isIdValid(offer) && HUNT_ITEM.equals(getStaticItemName(offer)))
                {
                    if (!active)
                    {
                        destroyObject(offer);
                    }
                    return;
                }
            }
        }
        if (active)
        {
            String table = VENDOR_TABLE_DIRECTORY + TIMES_VENDOR + ".iff";
            int row = dataTableSearchColumnForString(HUNT_ITEM, "item", table);
            if (row >= 0 && dataTableGetInt(table, row, "resourceAmount") > 0)
            {
                addOffer(container, table, row, HUNT_ITEM);
            }
        }
    }

    public int showInventorySUI(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params.getObjId("player");
        int profession = utils.getPlayerProfession(player);
        if (!hasObjVar(self, VENDOR_CONTAINER_LIST_OBJVAR))
        {
            sendSystemMessage(player, new string_id("set_bonus", "vendor_not_ready"));
            return SCRIPT_CONTINUE;
        }
        obj_id[] containerList = getObjIdArrayObjVar(self, VENDOR_CONTAINER_LIST_OBJVAR);
        obj_id container = null;
        if (isIdValid(containerList[profession]) && exists(containerList[profession]))
        {
            container = containerList[profession];
        }
        else 
        {
            container = containerList[0];
        }
        if (!isIdValid(container) || !exists(container))
        {
            sendSystemMessage(player, new string_id("set_bonus", "vendor_not_qualified"));
            return SCRIPT_CONTINUE;
        }
        refreshHuntOffer(self, container);
        queueCommand(player, (1880585606), container, "", COMMAND_PRIORITY_DEFAULT);
        return SCRIPT_CONTINUE;
    }
    public int showNonClassInventory(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params.getObjId("player");
        obj_id[] containerList = getObjIdArrayObjVar(self, VENDOR_CONTAINER_LIST_OBJVAR);
        obj_id container = containerList[0];
        if (!isIdValid(container) || !exists(container))
        {
            sendSystemMessage(player, new string_id("set_bonus", "vendor_not_qualified"));
            return SCRIPT_CONTINUE;
        }
        refreshHuntOffer(self, container);
        queueCommand(player, (1880585606), container, "", COMMAND_PRIORITY_DEFAULT);
        return SCRIPT_CONTINUE;
    }
}
