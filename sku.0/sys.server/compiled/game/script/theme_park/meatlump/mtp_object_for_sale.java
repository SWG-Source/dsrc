package script.theme_park.meatlump;

import script.dictionary;
import script.library.*;
import script.menu_info_types;
import script.obj_id;
import script.prose_package;
import script.string_id;

public class mtp_object_for_sale extends script.base_script
{
    public mtp_object_for_sale()
    {
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        setObjVar(self, township.OBJECT_FOR_SALE_ON_VENDOR, true);
        if (mtp_vendor.HUNT_ITEM.equals(getStaticItemName(self)))
        {
            messageTo(self, "checkHuntPreview", null, 5.0f, false);
        }
        return SCRIPT_CONTINUE;
    }

    // Remove the preview even when the buyer has left the vendor window open.
    public int checkHuntPreview(obj_id self, dictionary params) throws InterruptedException
    {
        if (mtp_vendor.HUNT_ITEM.equals(getStaticItemName(self))
                && mtp_vendor.VENDOR_CONTAINER_TEMPLATE.equals(getTemplateName(getContainedBy(self))))
        {
            if (holiday.isEndgameActive())
            {
                messageTo(self, "checkHuntPreview", null, 5.0f, false);
            }
            else
            {
                destroyObject(self);
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item == menu_info_types.ITEM_PUBLIC_CONTAINER_USE1)
        {
            if (confirmFunds(self, player))
            {
                processItemPurchase(self, player);
            }
            else 
            {
                sendSystemMessage(player, new string_id("spam", "buildabuff_nsf_buffee"));
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] attribs) throws InterruptedException
    {
        if (names == null || attribs == null || names.length != attribs.length)
        {
            return SCRIPT_CONTINUE;
        }
        final int firstFreeIndex = getFirstFreeIndex(names);
        if (firstFreeIndex >= 0 && firstFreeIndex < names.length)
        {
            names[firstFreeIndex] = utils.packStringId(new string_id("set_bonus", "vendor_cost"));
            attribs[firstFreeIndex] = createPureConcatenatedJoy(self);
        }
        return SCRIPT_CONTINUE;
    }
    public String createPureConcatenatedJoy(obj_id self) throws InterruptedException
    {
        String pureConcatenatedJoy = getString(new string_id("set_bonus", "vendor_sale_object_justify_line"));
        int creditCost = 0;
        int resourceCost = 1000;
        if (hasObjVar(self, "item.object_for_sale.cash_cost"))
        {
            creditCost = getIntObjVar(self, "item.object_for_sale.cash_cost");
        }
        if (hasObjVar(self, "item.object_for_sale.resource_cost"))
        {
            resourceCost = spring_fever.resourceCost(self);
        }
        pureConcatenatedJoy += "[" + resourceCost + "] " + getString(new string_id("static_item_n", township.MTP_LUMP)) + "\n";
        if (creditCost > 0)
        {
            pureConcatenatedJoy += creditCost + getString(new string_id("set_bonus", "vendor_credits"));
        }
        return pureConcatenatedJoy;
    }
    public boolean confirmFunds(obj_id self, obj_id player) throws InterruptedException
    {
        boolean canPay = false;
        boolean hasTheCredits = false;
        boolean hasTheResources = false;
        obj_id[] inventoryContents = getInventoryAndEquipment(player);
        int creditCost = getIntObjVar(self, "item.object_for_sale.cash_cost");
        int resourceCost = spring_fever.resourceCost(self);
        if (creditCost < 1)
        {
            hasTheCredits = true;
        }
        if (creditCost > 0)
        {
            if (money.hasFunds(player, money.MT_TOTAL, creditCost))
            {
                hasTheCredits = true;
            }
        }
        int resourcesInInventory = 0;
        if (resourceCost > 0)
        {
            for (obj_id inventoryObject : inventoryContents) {
                String itemName = getStaticItemName(inventoryObject);
                if (itemName != null && !itemName.equals("")) {
                    if (itemName.equals(township.MTP_LUMP)) {
                        int amountInResourceStack = getCount(inventoryObject);
                        if (amountInResourceStack > 0) {
                            resourcesInInventory = resourcesInInventory + amountInResourceStack;
                        }
                    }
                }
            }
        }
        if (resourcesInInventory >= resourceCost)
        {
            hasTheResources = true;
        }
        return hasTheCredits && hasTheResources;
    }
    public void processItemPurchase(obj_id self, obj_id player) throws InterruptedException
    {
        obj_id inventory = utils.getInventoryContainer(player);
        obj_id[] inventoryContents = getInventoryAndEquipment(player);
        int creditCost = getIntObjVar(self, "item.object_for_sale.cash_cost");
        int resourceCost = spring_fever.resourceCost(self);
        String myName = static_item.getStaticItemName(self);
        // A cached preview can still receive a request after stop. Static items can overload inventory.
        if (mtp_vendor.HUNT_ITEM.equals(myName) && (!holiday.isEndgameActive() || resourceCost <= 0
                || !isIdValid(inventory) || !exists(inventory) || getVolumeFree(inventory) < 1))
        {
            sendSystemMessage(player, new string_id("set_bonus", "vendor_cant_purchase"));
            return;
        }
        obj_id purchasedItem = static_item.createNewItemFunction(myName, inventory);
        CustomerServiceLog("Heroic-Token: ", "player " + getFirstName(player) + "(" + player + ") purchased item " + myName + "(" + purchasedItem + ")");
        if (!exists(purchasedItem))
        {
            sendSystemMessage(player, new string_id("set_bonus", "vendor_cant_purchase"));
            return;
        }
        String readableName = getString(parseNameToStringId(getName(self)));
        prose_package pp = new prose_package();
        pp = prose.setStringId(pp, new string_id("set_bonus", "vendor_item_purchased"));
        pp = prose.setTT(pp, readableName);
        sendSystemMessageProse(player, pp);
        if (creditCost > 0)
        {
            obj_id containedBy = getContainedBy(getContainedBy(getContainedBy(self)));
            money.requestPayment(player, containedBy, creditCost, "no_handler", null, false);
        }
        if (resourceCost > 0)
        {
            int remainingResourceCost = resourceCost;
            for (obj_id inventoryContent : inventoryContents) {
                if (remainingResourceCost > 0) {
                    obj_id inventoryObject = inventoryContent;
                    String itemName = getStaticItemName(inventoryObject);
                    if (itemName != null && !itemName.equals("")) {
                        if (itemName.equals(township.MTP_LUMP)) {
                            int numInStack = getCount(inventoryObject);
                            if (numInStack > 0) {
                                if (numInStack > remainingResourceCost) {
                                    setCount(inventoryObject, numInStack - remainingResourceCost);
                                    remainingResourceCost = 0;
                                } else {
                                    remainingResourceCost = remainingResourceCost - numInStack;
                                    destroyObject(inventoryObject);
                                }
                            }
                        }
                    }
                }
            }
        }
        return;
    }
    public string_id parseNameToStringId(String itemName) throws InterruptedException
    {
        String[] parsedString = split(itemName, ':');
        string_id itemNameSID;
        if (parsedString.length > 1)
        {
            String stfFile = parsedString[0];
            String reference = parsedString[1];
            itemNameSID = new string_id(stfFile, reference);
        }
        else 
        {
            String stfFile = parsedString[0];
            itemNameSID = new string_id(stfFile, " ");
        }
        return itemNameSID;
    }
}
