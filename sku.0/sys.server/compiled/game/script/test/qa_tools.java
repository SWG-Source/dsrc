package script.test;

import script.dictionary;
import script.obj_id;
import script.library.sui_paged_menu;
import script.library.sui_paged_menu.Item;
import script.library.sui_paged_menu.Page;
import script.library.sui;
import script.library.utils;

public class qa_tools extends script.base_script
{
    private static final String SESSION = "qa_tools";
    private static final String PID = SESSION + ".pid";
    private static final String CURSOR = SESSION + ".cursor";

    private static final Item ROOT = new Item("QA Navigation Test",
        numbered("A", 23), numbered("B", 10), numbered("C", 3),
        new Item("Test Menu D - Empty"),
        new Item("Test Menu E", new Item("Submenu", numbered("Nested", 3))));

    private static Item numbered(String name, int size)
    {
        Item[] items = new Item[size];
        for (int i = 0; i < size; ++i)
            items[i] = new Item("Test Item " + (i + 1), name + "-" + (i + 1));
        return new Item("Test Menu " + name, items);
    }

    private boolean canUse(obj_id player) throws InterruptedException
    {
        return isPlayer(player) && isGod(player) && getGodLevel(player) >= 50;
    }

    private void closeSession(obj_id player) throws InterruptedException
    {
        int old = utils.hasScriptVar(player, PID) ? utils.getIntScriptVar(player, PID) : -1;
        utils.removeScriptVarTree(player, SESSION);
        if (old >= 0)
            forceCloseSUIPage(old);
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        closeSession(self);
        return SCRIPT_CONTINUE;
    }

    public int openQaToolsPrototype(obj_id self, dictionary params) throws InterruptedException
    {
        closeSession(self);
        if (canUse(self))
            showMenu(self, new int[] { 0 });
        return SCRIPT_CONTINUE;
    }

    private void showMenu(obj_id player, int[] cursor) throws InterruptedException
    {
        Page page = sui_paged_menu.restore(ROOT, cursor);
        if (page == null)
            return;

        boolean back = cursor.length > 1;
        String prompt = "Navigation test only. Select an item to echo its ID.";
        int pid = sui.listbox(player, player, prompt, back ? sui.OK_CANCEL_REFRESH : sui.OK_CANCEL,
            page.title, page.rows, "handleQaToolsPrototype", false, false);
        if (pid < 0)
        {
            sendSystemMessageTestingOnly(player, "Could not open the QA navigation test.");
            return;
        }
        if (back)
            sui.listboxUseOtherButton(pid, "Back");
        setSUIProperty(pid, sui.LISTBOX_BTN_OK, sui.PROP_TEXT, "Select");
        setSUIProperty(pid, sui.LISTBOX_LIST, sui.PROP_SELECTEDROW, Integer.toString(page.selectedRow()));
        utils.setScriptVar(player, CURSOR, cursor);
        utils.setScriptVar(player, PID, pid);
        sui.showSUIPage(pid);
    }

    public int handleQaToolsPrototype(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || !self.equals(sui.getPlayerId(params)) || !params.containsKey("pageId")
            || !utils.hasScriptVar(self, PID) || params.getInt("pageId") != utils.getIntScriptVar(self, PID))
            return SCRIPT_CONTINUE;

        int[] cursor = utils.getIntArrayScriptVar(self, CURSOR);
        // Consume the callback before dispatching or opening another page.
        utils.removeScriptVarTree(self, SESSION);
        int button = sui.getIntButtonPressed(params);
        if (!canUse(self) || button == sui.BP_CANCEL)
            return SCRIPT_CONTINUE;

        Page page = sui_paged_menu.restore(ROOT, cursor);
        if (page == null)
            return SCRIPT_CONTINUE;
        if (button == sui.BP_REVERT)
        {
            if (cursor.length > 1)
                showMenu(self, page.back());
            return SCRIPT_CONTINUE;
        }
        if (button != sui.BP_OK)
            return SCRIPT_CONTINUE;

        int row = params.containsKey(sui.LISTBOX_SELECTEDROW) ? sui.getListboxSelectedRow(params) : -1;
        String action = page.select(row);
        if (action != null)
            sendSystemMessageTestingOnly(self, "Selected " + action);
        showMenu(self, page.nextCursor());
        return SCRIPT_CONTINUE;
    }
}
