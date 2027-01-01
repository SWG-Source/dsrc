package script.library;

import script.dictionary;
import script.menu_info;
import script.menu_info_data;
import script.obj_id;
import script.string_id;
import script.library.outpost_release.Entry;

/** Shared, server-side menu receipts. Only a compiled object script chooses capabilities or actions. */
public abstract class outpost_systems_menu extends outpost_systems
{
    private static final String RADIAL = "outpost.systems.offered.";
    private static final String DECISION = "outpost.systems.decision";

    protected static Entry binding(obj_id host, String stem, String... accepted)
    {
        if (!live(host))
            return null;
        String prefix = "outpost.systems." + stem;
        String id = getStringObjVar(host, prefix + "Id");
        String pin = getStringObjVar(host, prefix + "Pin");
        for (String capability : accepted)
            if (outpost_release.has(id, capability))
            {
                Entry entry = outpost_release.require(id, capability);
                return entry.fingerprint.equals(pin) && outpost_rules.seal(host, entry) != null ? entry : null;
            }
        return null;
    }

    protected static boolean atConsole(obj_id player, obj_id host)
    {
        return nearby(player, host, INTERACTION);
    }

    protected static void tell(obj_id player, String text)
    {
        if (playerHere(player))
            sendSystemMessage(player, text, null);
    }

    // One outstanding use per character and reserved menu slot. Never hijack a stock entry.
    protected static void offerMenu(Entry e, obj_id host, obj_id player, menu_info menu, int slot, String label)
        throws InterruptedException
    {
        if (!runsOn(host) || !playerHere(player))
            return;
        String key = RADIAL + slot;
        utils.removeScriptVar(player, key);
        String seal = outpost_rules.seal(host, e);
        if (seal == null || menu.getMenuItemByType(slot) != null)
            return;
        int added = menu.addRootMenu(slot, new string_id(label));
        if (added <= 0)
            return;
        menu_info_data item = menu.getMenuItemByType(slot);
        if (item == null)
            return;
        item.setServerNotify(true);
        utils.setScriptVar(player, key, new String[]{identity(host), e.id, e.fingerprint, seal});
    }

    protected static boolean chose(Entry e, obj_id host, obj_id player, int slot) throws InterruptedException
    {
        if (e == null || !runsOn(host) || !playerHere(player))
            return false;
        String key = RADIAL + slot;
        if (!utils.hasScriptVar(player, key))
            return false;
        String[] receipt = utils.getStringArrayScriptVar(player, key);
        if (receipt == null || receipt.length != 4 || !identity(host).equals(receipt[0])
            || !e.id.equals(receipt[1]) || !e.fingerprint.equals(receipt[2])
            || receipt[3] == null || !receipt[3].equals(outpost_rules.seal(host, e)))
            return false;
        return utils.removeScriptVar(player, key);
    }

    protected static final class Decision
    {
        public final obj_id host;
        public final String action, context;
        private final String entry, pin, seal;

        private Decision(String[] state)
        {
            host = obj_id.getObjId(Long.parseLong(state[0]));
            entry = state[1];
            pin = state[2];
            action = state[4];
            context = state[5];
            seal = state[6];
        }

        public boolean matches(Entry e, obj_id owner)
        {
            return e != null && host.equals(owner) && entry.equals(e.id) && pin.equals(e.fingerprint)
                && seal != null && seal.equals(outpost_rules.seal(owner, e));
        }
    }

    // The short inputbox overload tears down any filtered dialog from the same owner.
    // Keep a city hall's native naming dialog intact and pass MaxLength as the string SUI reads.
    protected static int numericInput(obj_id owner, obj_id player, String prompt, String title,
        String callback, int digits) throws InterruptedException
    {
        dictionary options = new dictionary();
        options.put(sui.INPUTBOX_INPUT + "-MaxLength", Integer.toString(digits));
        return sui.inputbox(owner, player, prompt, sui.OK_CANCEL, title, sui.INPUT_NORMAL, new String[0], callback, options);
    }

    protected static void remember(Entry e, obj_id host, obj_id player, int page, String action, String context)
        throws InterruptedException
    {
        utils.removeScriptVar(player, DECISION);
        String seal = outpost_rules.seal(host, e);
        if (page < 0 || seal == null || !utils.setScriptVar(player, DECISION, new String[]{
            identity(host), e.id, e.fingerprint, Integer.toString(page), action, context, seal}))
        {
            if (page >= 0)
                forceCloseSUIPage(page);
            tell(player, "The confirmation could not open. Use the object again.");
        }
    }

    protected static Decision accepted(obj_id player, dictionary data) throws InterruptedException
    {
        if (!playerHere(player) || data == null || !data.isObjId("player") || !player.equals(sui.getPlayerId(data))
            || !data.isInt("pageId") || !utils.hasScriptVar(player, DECISION))
            return null;
        String[] receipt = utils.getStringArrayScriptVar(player, DECISION);
        if (receipt == null || receipt.length != 7 || !Integer.toString(data.getInt("pageId")).equals(receipt[3])
            || !utils.removeScriptVar(player, DECISION) || sui.getIntButtonPressed(data) != sui.BP_OK)
            return null;
        return new Decision(receipt);
    }

    protected static void forget(obj_id player) throws InterruptedException
    {
        if (runsOn(player))
        {
            utils.removeScriptVar(player, DECISION);
            utils.removeScriptVarTree(player, "outpost.systems.offered");
        }
    }
}
