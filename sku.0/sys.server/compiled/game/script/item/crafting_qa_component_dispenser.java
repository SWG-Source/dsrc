package script.item;

import script.*;
import script.library.sui;
import script.library.utils;

public class crafting_qa_component_dispenser extends script.base_script
{
    public static final String DISPENSER_OBJVAR = "crafting_qa.componentDispenser";
    public static final String PRODUCT_OBJVAR = "crafting_qa.product";
    public static final String BATCH_ID_OBJVAR = "crafting_qa.batchId";
    public static final String DRAFT_SCHEMATIC_OBJVAR = "crafting_qa.draftSchematic";
    public static final String NO_FACTORY_OBJVAR = "crafting_qa.noFactory";
    public static final String STRING_KEY_OBJVAR = "crafting_qa.stringKey";
    public static final String NAME_TABLE = "crafting_qa_dispenser_n";
    public static final String DESCRIPTION_TABLE = "crafting_qa_dispenser_d";
    public static final String SYNTHETIC_CLOTH_KEY = "synthetic_cloth";
    public static final int CAPACITY = 500;

    public crafting_qa_component_dispenser()
    {
    }

    public boolean canUse(obj_id player) throws InterruptedException
    {
        return isIdValid(player) && isPlayer(player) && isGod(player) && getGodLevel(player) >= 50;
    }

    public boolean isValidDispenser(obj_id self) throws InterruptedException
    {
        return isIdValid(self) && hasObjVar(self, DISPENSER_OBJVAR) && getIntObjVar(self, DISPENSER_OBJVAR) == 1;
    }

    public int OnAttach(obj_id self) throws InterruptedException
    {
        if (isValidDispenser(self))
        {
            applyCanonicalStrings(self);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (isValidDispenser(self))
        {
            applyCanonicalStrings(self);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (!isValidDispenser(self) || !canUse(player))
        {
            return SCRIPT_CONTINUE;
        }

        applyCanonicalStrings(self);

        int dispenseMenu = mi.addRootMenu(menu_info_types.SERVER_MENU3, new string_id("Dispense Components"));
        mi.addSubMenu(dispenseMenu, menu_info_types.SERVER_MENU4, new string_id("Withdraw 1"));
        mi.addSubMenu(dispenseMenu, menu_info_types.SERVER_MENU5, new string_id("Withdraw 2"));
        mi.addSubMenu(dispenseMenu, menu_info_types.SERVER_MENU6, new string_id("Withdraw 5"));
        mi.addSubMenu(dispenseMenu, menu_info_types.SERVER_MENU7, new string_id("Withdraw 10"));
        mi.addSubMenu(dispenseMenu, menu_info_types.SERVER_MENU8, new string_id("Custom Quantity"));
        if (getCount(self) < CAPACITY)
        {
            mi.addRootMenu(menu_info_types.SERVER_MENU2, new string_id("Refill to 500"));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (!isValidDispenser(self) || !canUse(player))
        {
            logAction(player, self, "DENIED menu=" + item);
            return SCRIPT_CONTINUE;
        }

        if (item == menu_info_types.SERVER_MENU4)
        {
            withdraw(self, player, 1);
        }
        else if (item == menu_info_types.SERVER_MENU5)
        {
            withdraw(self, player, 2);
        }
        else if (item == menu_info_types.SERVER_MENU6)
        {
            withdraw(self, player, 5);
        }
        else if (item == menu_info_types.SERVER_MENU7)
        {
            withdraw(self, player, 10);
        }
        else if (item == menu_info_types.SERVER_MENU8)
        {
            sui.inputbox(self, player,
                "Enter a quantity from 1 to " + getCount(self) + ".",
                "Custom Withdrawal", "handleCustomWithdraw", 3, false, "1");
        }
        else if (item == menu_info_types.SERVER_MENU2)
        {
            sui.msgbox(self, player,
                "Refill this " + getProduct(self) + " dispenser from " + getCount(self) + " to " + CAPACITY + " units?",
                sui.YES_NO, "Refill QA Component Dispenser", "handleConfirmRefill");
        }
        return SCRIPT_CONTINUE;
    }

    public int handleCustomWithdraw(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!isValidDispenser(self) || !canUse(player) || sui.getIntButtonPressed(params) != sui.BP_OK)
        {
            return SCRIPT_CONTINUE;
        }

        String value = sui.getInputBoxText(params);
        int amount = utils.stringToInt(value);
        withdraw(self, player, amount);
        return SCRIPT_CONTINUE;
    }

    public void withdraw(obj_id self, obj_id player, int amount) throws InterruptedException
    {
        if (!isValidDispenser(self) || !canUse(player))
        {
            logAction(player, self, "DENIED withdraw amount=" + amount);
            return;
        }

        obj_id inventory = utils.getInventoryContainer(player);
        int remaining = getCount(self);
        int free = isIdValid(inventory) ? getVolumeFree(inventory) : 0;
        if (!isIdValid(inventory) || amount <= 0 || amount > remaining)
        {
            sendSystemMessageTestingOnly(player,
                "Unable to withdraw " + amount + ". Remaining units: " + remaining + "; free inventory slots: " + free + ".");
            return;
        }

        boolean queued = queueCommand(player, getStringCrc("extractobject"), self, Integer.toString(amount), COMMAND_PRIORITY_DEFAULT);
        logAction(player, self, "withdraw requested=" + amount + " queued=" + queued + " remaining=" + getCount(self));
        if (!queued)
        {
            sendSystemMessageTestingOnly(player,
                "Unable to queue the withdrawal of " + amount + " " + getProduct(self) + " component" + (amount == 1 ? "" : "s") + ".");
        }
    }

    public int handleConfirmRefill(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!isValidDispenser(self) || !canUse(player) || sui.getIntButtonPressed(params) != sui.BP_OK)
        {
            return SCRIPT_CONTINUE;
        }

        int oldCount = getCount(self);
        boolean refilled = setCount(self, CAPACITY);
        int newCount = getCount(self);
        logAction(player, self, "refill old=" + oldCount + " new=" + newCount + " success=" + refilled);
        if (refilled && newCount == CAPACITY)
        {
            sendSystemMessageTestingOnly(player, getProduct(self) + " dispenser refilled to " + CAPACITY + " units.");
        }
        else
        {
            sendSystemMessageTestingOnly(player, "Unable to refill the " + getProduct(self) + " dispenser.");
        }
        return SCRIPT_CONTINUE;
    }

    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] attribs) throws InterruptedException
    {
        if (!isValidDispenser(self) || names == null || attribs == null || names.length != attribs.length)
        {
            return SCRIPT_CONTINUE;
        }

        int idx = utils.getValidAttributeIndex(names);
        idx = addAttribute(names, attribs, idx, "qa_product", getProduct(self));
        idx = addAttribute(names, attribs, idx, "qa_batch_identifier", getBatchId(self));
        idx = addAttribute(names, attribs, idx, "qa_remaining", getCount(self) + " / " + CAPACITY);
        idx = addAttribute(names, attribs, idx, "qa_quality", "100%");
        addAttribute(names, attribs, idx, "qa_factory_use", "Prohibited");
        return SCRIPT_CONTINUE;
    }

    public int addAttribute(String[] names, String[] attribs, int idx, String name, String value)
    {
        if (idx < 0 || idx >= names.length) return idx;
        names[idx] = name;
        attribs[idx] = value;
        return idx + 1;
    }

    public String getProduct(obj_id self) throws InterruptedException
    {
        return hasObjVar(self, PRODUCT_OBJVAR) ? getStringObjVar(self, PRODUCT_OBJVAR) : "Component";
    }

    public void applyCanonicalStrings(obj_id self) throws InterruptedException
    {
        String stringKey = hasObjVar(self, STRING_KEY_OBJVAR) ? getStringObjVar(self, STRING_KEY_OBJVAR) : SYNTHETIC_CLOTH_KEY;
        if (!hasObjVar(self, STRING_KEY_OBJVAR))
        {
            setObjVar(self, STRING_KEY_OBJVAR, stringKey);
        }
        setName(self, "");
        setName(self, new string_id(NAME_TABLE, stringKey));
        setDescriptionStringId(self, new string_id(DESCRIPTION_TABLE, stringKey));
    }

    public String getBatchId(obj_id self) throws InterruptedException
    {
        return hasObjVar(self, BATCH_ID_OBJVAR) ? getStringObjVar(self, BATCH_ID_OBJVAR) : self.toString();
    }

    public void logAction(obj_id player, obj_id dispenser, String action) throws InterruptedException
    {
        CustomerServiceLog("craftingQaFrog",
            "player=" + player + " dispenser=" + dispenser + " batch=" + getBatchId(dispenser) + " product=" + getProduct(dispenser) + " " + action);
    }
}
