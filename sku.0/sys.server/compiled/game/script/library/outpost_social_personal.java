package script.library;

import java.util.Arrays;
import java.util.UUID;
import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_social.Book;
import script.library.outpost_social_screen.Form;
import static script.library.outpost_social.check;

/** The held badge can open controls only. All decisions and their receipts belong to the pinned character. */
public abstract class outpost_social_personal extends outpost_systems_menu
{
    protected static final int CARD = menu_info_types.SERVER_MENU39;
    protected static final int CAMP = menu_info_types.SERVER_MENU40;

    static String prefix(int slot)
    {
        check(slot == CARD || slot == CAMP, "Unknown personal control");
        return slot == CARD ? "outpost.social.card." : "outpost.social.camp.";
    }

    static Entry route(obj_id host, int slot)
    {
        String selector = prefix(slot) + "entry";
        if (!live(host) || !isPlayer(host) || !host.isAuthoritative() || !hasObjVar(host, selector)) return null;
        String id = getStringObjVar(host, selector);
        if (!outpost_release.has(id, "galaxy.extension/1")) return null;
        return outpost_extension.require(id, slot == CARD ? "M244" : "M488");
    }

    static Book open(obj_id host, int slot) throws InterruptedException
    {
        Entry rule = route(host, slot);
        check(rule != null, "No personal service on this character");
        return slot == CARD ? new Book(rule, host, "seconds") : new Book(rule, host, "scene", "seconds");
    }

    private static boolean held(obj_id badge, obj_id actor) throws InterruptedException
    {
        if (!live(badge) || !badge.isAuthoritative() || isMob(badge) || !playerHere(actor)
            || !hasScript(badge, "outpost.systems.social_badge") || isInSecureTrade(badge)) return false;
        obj_id inventory = utils.getInventoryContainer(actor);
        return live(inventory) && inventory.equals(getContainedBy(badge));
    }

    protected static void badgeMenu(obj_id self, obj_id player, menu_info menu, int slot) throws InterruptedException
    {
        if (!held(self, player)) return;
        Entry e = route(player, slot);
        if (e != null && hasScript(player, slot == CARD ? "outpost.systems.social_card" : "outpost.systems.social_camp"))
            offerMenu(e, self, player, menu, slot, slot == CARD ? "My introduction card" : "Group campsite");
    }

    protected static void badgeChoice(obj_id badge, obj_id player, int slot) throws InterruptedException
    {
        if (!held(badge, player)) return;
        Entry e = route(player, slot);
        if (!chose(e, badge, player, slot)) return;
        String key = prefix(slot) + "open";
        String nonce = UUID.randomUUID().toString();
        dictionary data = new dictionary();
        data.put("badge", badge);
        data.put("nonce", nonce);
        if (!utils.setScriptVar(badge, key, new String[]{nonce, identity(player), e.id, e.fingerprint})
            || !messageTo(player, slot == CARD ? "outpostOpenCard" : "outpostOpenCamp", data, 0, false))
        {
            utils.removeScriptVar(badge, key);
            tell(player, "Personal controls are unavailable. Reopen the badge when ready.");
        }
    }

    static Book fromBadge(obj_id player, dictionary data, int slot) throws InterruptedException
    {
        if (data == null || !data.isObjId("badge")) return null;
        obj_id badge = data.getObjId("badge");
        String key = prefix(slot) + "open";
        if (!held(badge, player) || !utils.hasScriptVar(badge, key)) return null;
        Book b = open(player, slot);
        String[] request = utils.getStringArrayScriptVar(badge, key);
        if (!Arrays.equals(request, new String[]{data.getString("nonce"), identity(player), b.rule.id, b.rule.fingerprint})
            || !utils.removeScriptVar(badge, key)) return null;
        return b;
    }

    private static String window(int slot, boolean owner)
    {
        return prefix(slot) + (owner ? "dialog" : "guest");
    }

    static void dismiss(obj_id host, int slot, boolean owner) throws InterruptedException
    {
        String key = window(slot, owner);
        if (!utils.hasScriptVar(host, key)) return;
        String[] rows = utils.getStringArrayScriptVar(host, key);
        utils.removeScriptVar(host, key);
        if (rows != null && rows.length >= 6) forceCloseSUIPage(Integer.parseInt(rows[2]));
    }

    protected static void closeViews(obj_id host, int slot) throws InterruptedException
    {
        dismiss(host, slot, true);
        if (slot == CARD) dismiss(host, slot, false);
    }

    static void display(Book b, int slot, obj_id viewer, Form f, boolean text) throws InterruptedException
    {
        check(playerHere(viewer) && (!text || f.commands.size() == 1), "Dialog cannot open");
        int rows = utils.getIntConfigSetting("GameServer", "suiListLimit");
        check(f.commands.size() <= (rows == 0 ? sui.MAX_ARRAY_SIZE : rows), "Too many choices for the server");
        boolean owner = b.host.equals(viewer);
        dismiss(b.host, slot, owner);
        String title = slot == CARD ? "Private introduction" : "Shared campsite";
        String callback = slot == CARD ? "outpostCardAnswer" : "outpostCampAnswer";
        int pid = text ? numericInput(b.host, viewer, f.prompt, title, callback, sui.MAX_INPUT_LENGTH)
            : f.commands.isEmpty() ? sui.msgbox(b.host, viewer, f.prompt, callback)
            : sui.listbox(b.host, viewer, f.prompt, sui.OK_CANCEL, title, f.labels.toArray(new String[0]), callback);
        check(pid >= 0, "Dialog could not be created");
        String[] state = new String[6 + f.commands.size()];
        state[0] = b.rule.id;
        state[1] = b.rule.fingerprint;
        state[2] = Integer.toString(pid);
        state[3] = identity(viewer);
        state[4] = Long.toString(b.version);
        state[5] = text ? "text" : "list";
        for (int i = 0; i < f.commands.size(); ++i) state[i + 6] = f.commands.get(i);
        if (!utils.setScriptVar(b.host, window(slot, owner), state))
        {
            forceCloseSUIPage(pid);
            throw new IllegalStateException("Cannot remember this dialog");
        }
    }

    static String take(Book b, int slot, dictionary data) throws InterruptedException
    {
        if (data == null || !data.isInt("pageId") || !data.isObjId("player")) return null;
        obj_id viewer = sui.getPlayerId(data);
        if (!playerHere(viewer)) return null;
        String key = window(slot, b.host.equals(viewer));
        if (!utils.hasScriptVar(b.host, key)) return null;
        String[] state = utils.getStringArrayScriptVar(b.host, key);
        if (state == null || state.length < 6 || !Integer.toString(data.getInt("pageId")).equals(state[2])
            || !identity(viewer).equals(state[3]) || !utils.removeScriptVar(b.host, key)) return null;
        if (state.length == 6 || !b.rule.id.equals(state[0]) || !b.rule.fingerprint.equals(state[1])
            || sui.getIntButtonPressed(data) != sui.BP_OK) return null;
        b.expect(outpost_social.natural(state[4]));
        if ("text".equals(state[5]) && state.length == 7) return state[6];
        String row = data.getString(sui.LISTBOX_LIST + "." + sui.PROP_SELECTEDROW);
        if (row == null || !row.matches("0|[1-9][0-9]*") || outpost_social.natural(row) >= state.length - 6) return null;
        return state[6 + Integer.parseInt(row)];
    }

    static boolean woke(obj_id host, int slot, dictionary data) throws InterruptedException
    {
        String key = prefix(slot) + "timer";
        String stamp = data == null ? null : data.getString("stamp");
        return stamp != null && utils.hasScriptVar(host, key) && stamp.equals(utils.getStringScriptVar(host, key))
            && utils.removeScriptVar(host, key);
    }

    static void heartbeat(Book b, int slot) throws InterruptedException
    {
        String key = prefix(slot) + "timer";
        if (!b.has("until"))
        {
            utils.removeScriptVar(b.host, key);
            return;
        }
        long next = b.now + (long)performance.PERFORMANCE_HEARTBEAT_TIME;
        if (b.alive("until")) next = Math.min(next, b.num("until"));
        String tag = b.rule.fingerprint + "/";
        if (utils.hasScriptVar(b.host, key))
        {
            String prior = utils.getStringScriptVar(b.host, key);
            if (prior != null && prior.startsWith(tag))
            {
                long when = outpost_social.natural(prior.substring(tag.length()));
                if (when > b.now && when <= next) return;
            }
        }
        dictionary data = new dictionary();
        data.put("stamp", tag + next);
        if (!utils.setScriptVar(b.host, key, tag + next)
            || !messageTo(b.host, slot == CARD ? "outpostCardSweep" : "outpostCampSweep", data, next - b.now, false))
        {
            utils.removeScriptVar(b.host, key);
            throw new IllegalStateException("Personal service timer unavailable");
        }
    }
}
