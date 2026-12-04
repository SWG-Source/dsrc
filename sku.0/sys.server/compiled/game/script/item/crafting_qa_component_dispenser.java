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

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (!isValidDispenser(self) || !canUse(player))
        {
            return SCRIPT_CONTINUE;
        }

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

        if (item == menu_info_types.SERVER_MENU2)
        {
            sui.msgbox(self, player,
                "Refill this " + getProduct(self) + " dispenser from " + getCount(self) + " to " + CAPACITY + " units?",
                sui.YES_NO, "Refill QA Component Dispenser", "handleConfirmRefill");
        }
        return SCRIPT_CONTINUE;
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
