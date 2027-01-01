package script.library;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import script.dictionary;
import script.obj_id;

/** One short-lived conversation per player. A client returns a row index,
 * first name or amount. Only the server selects an operation or an object. */
final class outpost_ledger_payment extends outpost_ledger
{
    private static final String PAGE = "outpost.ledgerReview.payment";
    private static final String CALLBACK = "outpostLedgerPayment";

    private outpost_ledger_payment() {}

    static String service(String feature)
    {
        switch (feature)
        {
            case "M187": return "Pearl auction";
            case "M188": return "Steel orders";
            case "M190": return "Two-person barter";
            case "M198": return "Send bank credits";
            case "M272": return "Chronicler deposit";
            case "M468": return "Through tickets";
            default: return null;
        }
    }

    static void requireDesk(Book b)
    {
        need(service(b.entry.value("feature")) != null && !isMob(b.host) &&
            hasScript(b.host, "outpost.ledger.account") && hasScript(b.host, "outpost.ledger.counter") &&
            b.entry.id.equals(binding(b.host, "outpost.ledgerUse")), "Use a dedicated payment counter.");
    }

    static void start(Book b, obj_id player) throws InterruptedException
    {
        requireDesk(b);
        dictionary d = new dictionary();
        d.put("player", player);
        d.put("host", b.host);
        d.put("entry", b.entry.id);
        d.put("pin", b.entry.fingerprint);
        d.put("release", outpost_release.release());
        d.put("revision", Long.toString(b.version));
        new Visit(b, player, d).show();
    }

    static void dismiss(obj_id player) throws InterruptedException
    {
        utils.removeScriptVar(player, PAGE);
    }

    static void respond(Book b, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!here(player) || !utils.hasScriptVar(player, PAGE)) return;
        dictionary d = utils.getDictionaryScriptVar(player, PAGE);
        if (d == null || !same(player, d.getObjId("player")) || !same(b.host, d.getObjId("host")) ||
            params.getInt("pageId") != d.getInt("page") || !utils.removeScriptVar(player, PAGE) ||
            sui.getIntButtonPressed(params) != sui.BP_OK) return;
        requireDesk(b);
        peaceful(player);
        withinReach(player, b.host);
        if (!matches(b, d))
        {
            sendSystemMessage(player, "Your quote changed. Check the latest terms before confirming.", null);
            start(b, player);
            return;
        }
        new Visit(b, player, d).next(params);
    }

    static boolean matches(Book b, dictionary d)
    {
        return same(b.host, d.getObjId("host")) && b.entry.id.equals(d.getString("entry")) &&
            b.entry.fingerprint.equals(d.getString("pin")) && outpost_release.release().equals(d.getString("release")) &&
            Long.toString(b.version).equals(d.getString("revision"));
    }

    // Follow an authenticated response once. Never retry a declined player
    // debit here. No callback is interpreted as proof of a flight or quest.
    static void afterBank(Book b, String tag, boolean paid) throws InterruptedException
    {
        requireDesk(b);
        String id = b.entry.id;
        switch (b.entry.value("feature"))
        {
            case "M187":
                if (paid || "bid".equals(tag)) outpost_ledger_trade.settleAuction(id, b.host);
                break;
            case "M188":
                if (paid) outpost_ledger_trade.finishSteelOrder(id, b.host, b.object("buyer"), false, b.version);
                break;
            case "M190":
                if (paid && "credits".equals(tag))
                    outpost_ledger_trade.settleBarter(id, b.host, b.object("left"), b.number("offer"), false);
                break;
            case "M198":
                if (paid || "deposit".equals(tag)) outpost_ledger_trade.remittanceStatus(id, b.host);
                break;
            case "M272":
                if (paid && "escrow".equals(tag))
                    outpost_ledger_custody.fundQuest(id, b.host, b.object("author"), b.object("rifle"), b.count("credits"),
                        b.value("publication"), b.number("draft"));
                if (paid && "payout".equals(tag))
                    outpost_ledger_custody.resolveQuest(id, b.host, b.object("winner"), b.owns("author", b.object("winner")),
                        b.number("draft"));
                break;
            case "M468":
                if (paid || "fare".equals(tag)) outpost_ledger_routes.refreshPassage(id, b.host);
                break;
            default: break;
        }
    }

    static String name(obj_id player)
    {
        String first = getPlayerName(player);
        return first != null && first.matches("[a-zA-Z'-]+") ? first + " (" + code(player) + ")" : code(player);
    }

    static String itemName(String template)
    {
        return template.substring(template.lastIndexOf('/') + 1).replace(".iff", "").replace('_', ' ');
    }

    static String describe(obj_id item)
    {
        local(item);
        String label = itemName(getTemplateName(item)) + " #" + code(item);
        if (isResourceContainer(item))
            return label + " type " + code(getResourceContainerResourceType(item)) +
                " x " + getResourceContainerQuantity(item);
        int count = getCount(item);
        return count > 1 ? label + " x " + count : label;
    }

    /** Commit only the rows offered on this exact page. Never accept an
     * object ID, handler name, release revision or price from a form field. */
    static final class Visit
    {
        final Book b;
        final String feature;
        final obj_id player;
        final dictionary d;
        final Map<String,String> actions = new LinkedHashMap<>();
        final String title;
        final String status;

        Visit(Book book, obj_id actor, dictionary data) throws InterruptedException
        {
            b = book;
            player = actor;
            d = data;
            feature = b.entry.value("feature");
            title = service(feature);
            status = outpost_ledger_offers.menu(this);
        }

        void add(String key, String action)
        {
            actions.put(key, action);
        }

        String action() { return d.getString("action"); }
        obj_id item() { return d.getObjId("item"); }
        obj_id other() { return d.getObjId("other"); }
        int amount() { return d.getInt("amount"); }

        void save(String step, int page) throws InterruptedException
        {
            need(page >= 0, "Reopen the counter.");
            d.put("page", page);
            d.put("step", step);
            need(utils.setScriptVar(player, PAGE, d), "Reopen the review.");
        }

        void list(String step, String prompt, Map<String,String> rows) throws InterruptedException
        {
            need(!rows.isEmpty() && rows.size() <= sui.MAX_ARRAY_SIZE, "Choose fewer items.");
            d.put("choices", rows.keySet().toArray(new String[0]));
            save(step, sui.listbox(b.host, player, prompt, sui.OK_CANCEL, title, rows.values().toArray(new String[0]), CALLBACK));
        }

        void show() throws InterruptedException
        {
            if (actions.isEmpty()) sendSystemMessage(player, status, null);
            else list("actions", status, actions);
        }

        void enter(String field, String prompt) throws InterruptedException
        {
            int width = "name".equals(field) ? 64 : 10;
            save(field, sui.inputbox(b.host, player, prompt, title, CALLBACK, width, false, ""));
        }

        String selected(dictionary params)
        {
            String[] keys = d.getStringArray("choices");
            String s = params.getString(sui.LISTBOX_LIST + "." + sui.PROP_SELECTEDROW);
            need(keys != null && s != null && s.matches("[0-9]{1,2}"), "Select a row.");
            int i = Integer.parseInt(s);
            need(i < keys.length, "Select one of the displayed rows.");
            return keys[i];
        }

        void choose(String key) throws InterruptedException
        {
            d.put("action", key);
            switch (key)
            {
                case "bid":
                    if (outpost_ledger_offers.floor(b) > Integer.MAX_VALUE) return;
                    enter("amount", "Enter a whole bid of at least " + outpost_ledger_offers.floor(b) +
                        " bank credits. A funded bid is held until outbid or sold.");
                    return;
                case "invite":
                case "send":
                    enter("name", "send".equals(key) ? "Enter the recipient's exact first name. Verify the name and ID before paying." :
                        "Enter the first name of the trader beside this vault. You will offer the first item and credits.");
                    return;
                case "publish":
                    items("issue", pgc_quests.PGC_QUEST_HOLOCRON_TEMPLATE);
                    return;
                case "list": items("item", b.terms.value("lot")); return;
                case "fill": items("item", null); return;
                case "join":
                    outpost_ledger_barter.takeInvitation(this);
                    items("item", b.terms.value("exchange"));
                    return;
                case "editLeft": items("item", b.terms.value("offer")); return;
                case "editRight": items("item", b.terms.value("exchange")); return;
                default: review();
            }
        }

        void items(String field, String template) throws InterruptedException
        {
            obj_id bag = inventory(player);
            obj_id[] objects = getContents(bag);
            Map<String,String> rows = new LinkedHashMap<>();
            boolean oversized = false;
            if (objects != null) for (obj_id item : objects)
            {
                if (!here(item) || !same(getContainedBy(item), bag) || !isObjectPersisted(item) ||
                    isInSecureTrade(item)) continue;
                if (template == null)
                {
                    if (!isResourceContainer(item) || !b.owns("type", getResourceContainerResourceType(item))) continue;
                    int n = getResourceContainerQuantity(item);
                    if (n < 1) continue;
                    if (n > b.count("remaining"))
                    {
                        oversized = true;
                        continue;
                    }
                }
                else if (!template.equals(getTemplateName(item))) continue;
                try
                {
                    if ("issue".equals(field)) outpost_ledger_publication.available(item, player);
                    else tradeable(item);
                    rows.put(code(item), describe(item));
                }
                catch (IllegalArgumentException unavailable) { continue; }
                if (rows.size() > sui.MAX_ARRAY_SIZE)
                {
                    sendSystemMessage(player, "Keep at most " + sui.MAX_ARRAY_SIZE +
                        " matching items at the top level of your inventory, then reopen this counter.", null);
                    return;
                }
            }
            String prompt = template == null ? "Choose a steel stack. " + b.count("remaining") + " units remain at " +
                b.count("price") + " credits per unit. Split larger stacks in your inventory first." :
                "issue".equals(field) ? "Choose your original unactivated Chronicle with no stock prize attached." :
                "Choose a tradeable " + itemName(template) + " from your inventory.";
            if (rows.isEmpty())
            {
                sendSystemMessage(player, (oversized ? "Your stack exceeds the remaining order. " :
                    "No eligible top-level item was found. ") + prompt, null);
                return;
            }
            list(field, prompt, rows);
        }

        void readName(dictionary params) throws InterruptedException
        {
            String raw = sui.getInputBoxText(params);
            String first = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
            obj_id other = first.matches("[a-z'-]{1,64}") ? getPlayerIdFromFirstName(first) : null;
            if (!isIdValid(other) || same(player, other) || !playerExists(other) || !first.equals(getPlayerName(other)))
            {
                enter("name", "Choose a different existing character by their exact first name.");
                return;
            }
            d.put("other", other);
            d.put("first", first);
            if ("send".equals(action()))
                enter("amount", "Amount for " + name(other) + " from 1 to " + b.terms.num("limit") +
                    " credits, plus a fee of " + b.terms.num("fee") + ".");
            else
            {
                peaceful(other);
                withinReach(other, b.host);
                items("item", b.terms.value("offer"));
            }
        }

        void readAmount(dictionary params) throws InterruptedException
        {
            String raw = sui.getInputBoxText(params);
            long n = raw != null && raw.matches("[1-9][0-9]{0,9}") ? Long.parseLong(raw) : 0;
            boolean bid = "bid".equals(action());
            long low = bid ? outpost_ledger_offers.floor(b) : 1;
            int high = bid ? Integer.MAX_VALUE : b.terms.num("limit");
            int fee = "send".equals(action()) ? b.terms.num("fee") : 0;
            if (n < low || n > high || n + fee > getBankBalance(player))
            {
                enter("amount", "Use whole credits from " + low + " to " + high +
                    " within your bank balance" + (fee == 0 ? "." : " after allowing for the " + fee + " credit fee."));
                return;
            }
            d.put("amount", (int)n);
            review();
        }

        void review() throws InterruptedException
        {
            String question = outpost_ledger_offers.question(this);
            d.put("question", question);
            save("confirm", sui.msgbox(b.host, player, question, sui.YES_NO, title, CALLBACK));
        }

        void next(dictionary params) throws InterruptedException
        {
            String step = d.getString("step");
            if ("actions".equals(step))
            {
                String choice = selected(params);
                if (actions.containsKey(choice)) choose(choice);
                else show();
                return;
            }
            if (!actions.containsKey(action()))
            {
                show();
                return;
            }
            switch (step)
            {
                case "name": readName(params); return;
                case "amount": readAmount(params); return;
                case "issue":
                    d.put("issue", ref(selected(params)));
                    items("item", b.terms.value("rifle"));
                    return;
                case "item":
                    d.put("item", ref(selected(params)));
                    if ("invite".equals(action()) || "editLeft".equals(action()) || "publish".equals(action()))
                        enter("amount", "Enter the number of bank credits to include, from 1 to " + b.terms.num("limit") + ".");
                    else review();
                    return;
                case "confirm":
                    need(outpost_ledger_offers.question(this).equals(d.getString("question")),
                        "The offer changed. Reopen the counter.");
                    String result = outpost_ledger_offers.commit(this);
                    sendSystemMessage(player, result, null);
                    sendDirtyObjectMenuNotification(b.host);
                    return;
                default: throw new IllegalArgumentException("Review this operation again.");
            }
        }
    }
}
