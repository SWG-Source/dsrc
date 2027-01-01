package script.library;

import script.dictionary;
import script.menu_info;
import script.menu_info_data;
import script.menu_info_types;
import script.obj_id;
import script.string_id;
import script.library.outpost_release.Entry;

/** Fixed radial actions on a dedicated provisioned authority. No client-supplied dispatch or price. */
public abstract class outpost_ledger_counter extends outpost_ledger
{
    protected static final int ACTION = menu_info_types.SERVER_MENU42;
    protected static final int RETIRE = menu_info_types.SERVER_MENU43;
    private static final String TARGET = "outpost.ledgerUse";
    private static final String MENU = "outpost.ledgerReview.slot";
    private static final String DIALOG = "outpost.ledgerReview.dialog";

    private static Book open(obj_id self) throws InterruptedException
    {
        need(!isPlayer(self) && !hasScript(self, "outpost.personal.guard") &&
            !hasScript(self, "outpost.ledger.journal") && hasObjVar(self, TARGET),
            "This counter needs a dedicated non-player host with an approved operation.");
        String id = getStringObjVar(self, TARGET);
        Entry e = outpost_release.require(id, "galaxy.extension/1");
        switch (e.value("feature"))
        {
            case "M005": return new Book(outpost_extension.require(id, "M005"), self);
            case "M017": return new Book(outpost_extension.require(id, "M017"), self);
            case "M033": return new Book(outpost_extension.require(id, "M033"), self);
            case "M036": return new Book(outpost_extension.require(id, "M036"), self);
            case "M040": return new Book(outpost_extension.require(id, "M040"), self);
            case "M072": return new Book(outpost_extension.require(id, "M072"), self);
            case "M164": return new Book(outpost_extension.require(id, "M164"), self);
            case "M187": return new Book(outpost_extension.require(id, "M187"), self);
            case "M188": return new Book(outpost_extension.require(id, "M188"), self);
            case "M190": return new Book(outpost_extension.require(id, "M190"), self);
            case "M198": return new Book(outpost_extension.require(id, "M198"), self);
            case "M204": return new Book(outpost_extension.require(id, "M204"), self);
            case "M272": return new Book(outpost_extension.require(id, "M272"), self);
            case "M404": return new Book(outpost_extension.require(id, "M404"), self);
            case "M408": return new Book(outpost_extension.require(id, "M408"), self);
            case "M468": return new Book(outpost_extension.require(id, "M468"), self);
            default: throw new IllegalArgumentException("This feature has no counter action.");
        }
    }

    protected static void provision(obj_id self) throws InterruptedException
    {
        Book b = open(self);
        if ("M033".equals(b.entry.value("feature")) && b.is("empty"))
            outpost_ledger_goods.sealPack(b.entry.id, self);
    }

    protected static boolean permitMove(obj_id self, obj_id item, obj_id from, obj_id to, obj_id transferer)
        throws InterruptedException
    {
        if (isIdValid(transferer) && isPlayer(transferer)) return false;
        Book b = open(self);
        return b.has("move") && b.has("route") && (same(from, self) || same(to, self)) &&
            (code(item) + ":" + code(from) + ":" + code(to)).equals(b.value("route"));
    }

    protected static boolean portable(obj_id self) throws InterruptedException
    {
        Book b = open(self);
        return "M033".equals(b.entry.value("feature")) && (b.is("sealed") || b.is("delivered")) ||
            "M017".equals(b.entry.value("feature")) && !b.is("switching");
    }

    static final class Offer
    {
        final String action, title, question, detail;
        final obj_id item;

        Offer(String action, String title, String question, obj_id item)
        {
            this(action, title, question, item, "");
        }

        Offer(String action, String title, String question, obj_id item, String detail)
        {
            this.action = action;
            this.title = title;
            this.question = question;
            this.item = item;
            this.detail = detail;
        }

        String choice()
        {
            return (isIdValid(item) ? code(item) : "-") + "/" + detail;
        }
    }

    static Offer notice(String title, String message)
    {
        return new Offer("notice", title, message, null);
    }

    static obj_id choose(obj_id container, String template, boolean print)
    {
        obj_id[] items = getContents(container);
        obj_id found = null;
        if (items == null) return null;
        for (obj_id item : items)
        {
            if (!here(item) || !same(getContainedBy(item), container) || !isObjectPersisted(item) ||
                !template.equals(getTemplateName(item)) || isInSecureTrade(item)) continue;
            if (print && hasObjVar(item, "outpost.print.serial")) continue;
            if (isIdValid(found) && !print) return null;
            if (!isIdValid(found) || found.getValue() > item.getValue()) found = item;
        }
        return found;
    }

    private static Offer print(Book b, obj_id player, int slot)
    {
        int count = b.has("count") ? b.count("count") : 0;
        if (slot == RETIRE && !b.is("reserved"))
        {
            for (int i = count; i > 0; --i)
                if (b.owns("buyer." + i, player) && b.has("moved.print" + i))
                    return notice("Check latest print receipt", "Your delivered print number " + i + " of " +
                        b.count("limit") + " was signed by " + b.value("artistName." + i) + ".");
            return null;
        }
        if (b.is("reserved"))
        {
            boolean buyer = b.owns("buyer." + count, player);
            if (slot == RETIRE)
                return !b.pending() && !b.has("paid.print" + count) && (buyer || b.owns("artist", player))
                    ? new Offer("retire", "Retire unpaid print", "Retire number " + count +
                        " permanently? It cannot be used for another sale.", b.object("print." + count)) : null;
            if (!buyer) return null;
            if (b.pending()) return notice("Check print payment", "Payment is awaiting its original bank response. Check this sale again later.");
            boolean paid = b.has("paid.print" + count);
            if (!paid && !b.current()) return notice("Check print reservation", "The terms changed. Retire the unpaid number or contact the gallery.");
            return new Offer("resume", paid ? "Collect paid print" : "Resume print purchase",
                paid ? "Collect paid print number " + count + " without another charge?" :
                "Pay " + b.count("price") + " bank credits for reserved print number " + count + "?",
                b.object("print." + count));
        }
        if (slot != ACTION || !b.current() || count >= b.terms.num("limit") ||
            same(player, b.terms.object("artist"))) return null;
        obj_id item = choose(b.host, b.terms.value("print"), true);
        if (!isIdValid(item)) return null;
        return new Offer("buy", "Review numbered print", "Buy print number " + (count + 1) + " of " +
            b.terms.num("limit") + " for " + b.terms.num("price") +
            " bank credits? Return here after bank confirmation to collect this print.", item);
    }

    private static Offer quote(Book b, obj_id player, int slot) throws InterruptedException
    {
        String feature = b.entry.value("feature");
        if (outpost_ledger_journal.slot(slot)) return outpost_ledger_journal.quote(b, player, slot);
        if (slot != ACTION && (slot != RETIRE || !("M005".equals(feature) || "M164".equals(feature)))) return null;
        peaceful(player);
        if ("M033".equals(feature)) directInventory(player, b.host);
        else withinReach(player, b.host);
        String service = outpost_ledger_payment.service(feature);
        if (service != null)
        {
            outpost_ledger_payment.requireDesk(b);
            return new Offer("payment", service, service, null);
        }
        switch (feature)
        {
            case "M072":
            case "M164":
            case "M404":
            case "M408":
                return outpost_ledger_desk.quote(b, player, slot == RETIRE);
            case "M005":
                return print(b, player, slot);
            case "M017":
                if (!b.current() || !b.owns("operator", player) || (!b.is("ready") && !b.is("switching"))) return null;
                room(player, b.host, true);
                Entry parent = outpost_extension.binding(b.entry);
                if (b.is("ready") && !outpost_items_house.canSwitch(parent, b.host)) return null;
                boolean on = "on".equals(parent.value("transition"));
                return new Offer(on ? "on" : "off", "Review stage lighting",
                    "Switch the approved lamps in this room " + (on ? "on" : "off") +
                    "? Moved lamps stay suspended.", null);
            case "M033":
                if (b.is("sealed")) return new Offer("cards", "Open pilot pack",
                    "Open this pack and draw three different cards from its original pool? The draw is final.", null);
                if (b.is("drawn") && b.owns("holder", player))
                    return new Offer("cards", "Resume pilot pack", "Collect the remaining cards from the same draw?", null);
                return null;
            case "M036":
                if (b.is("complete")) return b.owns("credited", player) ?
                    notice("Check museum credit", "Your fossil completed this display. The donation is recorded.") : null;
                if (b.is("reserved") && !b.owns("donor", player)) return null;
                obj_id fossil = b.is("reserved") ? b.object("fossil") : choose(inventory(player), b.terms.value("fossil"), false);
                if (!isIdValid(fossil)) return notice("Review fossil donation",
                    "Keep exactly one eligible fossil directly in your inventory and finish any pending trades.");
                return new Offer("donate", "Review fossil donation",
                    "Donate this fossil permanently to complete the display and record your contribution?", fossil);
            case "M040":
                if (b.is("returned")) return null;
                if (!b.is("empty") && !b.owns("lender", player)) return null;
                if (b.is("held") || b.is("exhibited")) return new Offer("recall", "Recall exhibit",
                    "Remove your exhibit and return it to your inventory? A full bag keeps it in protected storage.", b.object("item"));
                if (!b.current()) return null;
                obj_id item = b.is("depositing") ? b.object("item") : choose(inventory(player), b.terms.value("relic"), false);
                if (!isIdValid(item)) return notice("Review exhibit loan",
                    "Keep exactly one eligible relic directly in your inventory and finish any pending trades.");
                return new Offer("lend", "Review exhibit loan", b.is("depositing") ?
                    "Resume the original exhibition loan under the same deadline?" :
                    "Lend this relic to the exhibition for up to " + b.terms.num("duration") +
                    " seconds? You can recall it early at this locker.", item);
            case "M204":
                if (b.is("funding")) return b.owns("tenant", player)
                    ? new Offer("lease", "Check rent payment", "Check your original payment and start the lease if confirmed?", null) : null;
                if (b.is("leased") && now() < b.number("end")) return b.owns("tenant", player)
                    ? notice("Check room lease", "Your paid lease is still active. Use the suite entrance.") : null;
                if (!b.current()) return null;
                int fee = cost(b.terms.num("rent"), b.terms.num("terms"));
                int term = cost(b.terms.num("period"), b.terms.num("terms"));
                return new Offer("rent", "Review suite lease", "Rent this suite for " + term + " seconds for " + fee +
                    " bank credits total? Reopen this counter to check payment and start your lease.", b.terms.object("room"));
            default:
                return null;
        }
    }

    private static dictionary ticket(Book b, obj_id player, Offer offer, int slot)
    {
        dictionary d = new dictionary();
        d.put("self", b.host);
        d.put("player", player);
        d.put("slot", slot);
        d.put("entry", b.entry.id);
        d.put("pin", b.entry.fingerprint);
        d.put("release", outpost_release.release());
        d.put("revision", Long.toString(b.version));
        d.put("action", offer.action);
        d.put("choice", offer.choice());
        d.put("question", offer.question);
        return d;
    }

    private static Offer confirm(Book b, obj_id player, dictionary saved) throws InterruptedException
    {
        need(same(player, saved.getObjId("player")) && same(b.host, saved.getObjId("self")) &&
            b.entry.id.equals(saved.getString("entry")) && b.entry.fingerprint.equals(saved.getString("pin")) &&
            outpost_release.release().equals(saved.getString("release")) &&
            Long.toString(b.version).equals(saved.getString("revision")), "Review this operation again.");
        Offer current = quote(b, player, saved.getInt("slot"));
        need(current != null && current.action.equals(saved.getString("action")) &&
            current.choice().equals(saved.getString("choice")) && current.question.equals(saved.getString("question")),
            "The offer has changed.");
        return current;
    }

    private static void option(Book b, obj_id player, menu_info menu, int slot) throws InterruptedException
    {
        utils.removeScriptVar(player, MENU + slot);
        if (menu.getMenuItemByType(slot) != null) return;
        Offer offer = quote(b, player, slot);
        if (offer == null) return;
        int index = menu.addRootMenu(slot, new string_id(offer.title));
        menu_info_data item = index > 0 ? menu.getMenuItemById(index) : null;
        if (item != null && utils.setScriptVar(player, MENU + slot, ticket(b, player, offer, slot)))
            item.setServerNotify(true);
    }

    protected static void listActions(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        actor(player);
        Book b = open(self);
        option(b, player, menu, ACTION);
        if ("M005".equals(b.entry.value("feature")) || "M164".equals(b.entry.value("feature")))
            option(b, player, menu, RETIRE);
    }

    protected static void listJournal(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        actor(player);
        for (int slot : outpost_ledger_journal.slots())
        {
            if (!outpost_ledger_journal.installed(self, slot)) continue;
            try { option(outpost_ledger_journal.open(self, slot), player, menu, slot); }
            catch (IllegalArgumentException | IllegalStateException unavailable)
            {
                // An inaccessible or outdated record must not hide the other records.
            }
        }
    }

    private static Book reopen(obj_id self, int slot) throws InterruptedException
    {
        return outpost_ledger_journal.slot(slot) ? outpost_ledger_journal.open(self, slot) : open(self);
    }

    protected static void reviewAction(obj_id self, obj_id player, int slot) throws InterruptedException
    {
        if (slot != ACTION && slot != RETIRE && !outpost_ledger_journal.slot(slot) ||
            !here(player) || !utils.hasScriptVar(player, MENU + slot)) return;
        dictionary data = utils.getDictionaryScriptVar(player, MENU + slot);
        if (data == null || !same(self, data.getObjId("self")) || slot != data.getInt("slot") ||
            !utils.removeScriptVar(player, MENU + slot)) return;
        Book b = reopen(self, slot);
        Offer offer = confirm(b, player, data);
        utils.removeScriptVar(player, DIALOG);
        outpost_ledger_payment.dismiss(player);
        if ("payment".equals(offer.action))
        {
            outpost_ledger_payment.start(b, player);
            return;
        }
        if ("notice".equals(offer.action))
        {
            sendSystemMessage(player, offer.question, null);
            return;
        }
        int page = sui.msgbox(self, player, offer.question, sui.YES_NO, offer.title, "outpostLedgerDecision");
        need(page >= 0, "Reopen the menu to confirm.");
        data.put("page", page);
        need(utils.setScriptVar(player, DIALOG, data), "Reopen this offer.");
    }

    protected static void paymentAction(obj_id self, dictionary params) throws InterruptedException
    {
        if (params != null && params.containsKey("pageId"))
            outpost_ledger_payment.respond(open(self), params);
    }

    protected static void decideAction(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || !params.containsKey("pageId")) return;
        obj_id player = sui.getPlayerId(params);
        if (!here(player) || !utils.hasScriptVar(player, DIALOG)) return;
        dictionary saved = utils.getDictionaryScriptVar(player, DIALOG);
        if (saved == null || !same(self, saved.getObjId("self")) || !same(player, saved.getObjId("player")) ||
            params.getInt("pageId") != saved.getInt("page") || !utils.removeScriptVar(player, DIALOG) ||
            sui.getIntButtonPressed(params) != sui.BP_OK) return;

        Book b = reopen(self, saved.getInt("slot"));
        Offer offer = confirm(b, player, saved);
        String id = b.entry.id;
        String answer;
        Receipt result;
        switch (offer.action)
        {
            case "recoverSpear":
            case "contribute":
            case "refund":
            case "cancelArch":
            case "unload":
            case "requestRelay":
            case "passRelay":
            case "returnRelay":
                answer = outpost_ledger_desk.apply(b, player, offer);
                break;
            case "buy":
            case "resume":
                boolean resume = "resume".equals(offer.action);
                int number = b.has("count") ? b.count("count") : 0;
                if (!resume) ++number;
                String sale = resume ? b.value("sale." + number) : "run." + code(self) + "." + number;
                int price = resume ? b.count("price") : b.terms.num("price");
                result = outpost_ledger_goods.buyPrint(id, self, player, offer.item, sale, price, b.version);
                answer = "delivered".equals(result.state) ? "Print number " + number + " was delivered." :
                    result.waitingForBank ? "Payment is pending. Reopen this counter to collect print number " + number + "." :
                    "The payment was declined. Review your bank balance or retire the unpaid number.";
                break;
            case "retire":
                outpost_ledger_goods.retirePrint(id, self, player, b.version);
                answer = "This unpaid print number is permanently retired.";
                break;
            case "on":
            case "off":
                result = outpost_ledger_goods.lightStage(id, self, player, "on".equals(offer.action), b.version);
                int skipped = 0;
                for (String key : result.facts.keySet()) if (key.startsWith("suspended.")) ++skipped;
                answer = skipped == 0 ? "Stage switch updated. All registered lamps responded." :
                    "Stage switch updated. Review the " + skipped + " suspended lamp bindings.";
                break;
            case "cards":
                outpost_ledger_goods.openPack(id, self, player);
                answer = "All three cards from this draw were delivered.";
                break;
            case "donate":
                outpost_ledger_custody.donateFossil(id, self, player, offer.item, b.version);
                answer = "The display is complete and your donation is recorded.";
                break;
            case "lend":
                result = outpost_ledger_custody.lendExhibit(id, self, player, offer.item);
                answer = "returned".equals(result.state) ? "The exhibition changed. Your item stays in your inventory." :
                    "The original exhibit is in protected custody. Reopen this locker to recall it.";
                break;
            case "recall":
                outpost_ledger_custody.recallExhibit(id, self, player, self);
                answer = "Your original exhibit was returned.";
                break;
            case "rent":
            case "lease":
                result = "rent".equals(offer.action)
                    ? outpost_ledger_custody.rentSuite(id, self, player, offer.item,
                        cost(b.terms.num("rent"), b.terms.num("terms")), b.version)
                    : outpost_ledger_custody.leaseStatus(id, self);
                answer = "leased".equals(result.state) ? "Your room lease has started." :
                    result.waitingForBank ? "Rent payment is pending. Use this counter again to check its status." :
                    "No lease started. Check your bank balance before reviewing the suite again.";
                break;
            default:
                if (!outpost_ledger_journal.slot(saved.getInt("slot"))) return;
                answer = outpost_ledger_journal.apply(b, player, offer);
                break;
        }
        sendSystemMessage(player, answer, null);
        sendDirtyObjectMenuNotification(self);
    }

    protected static void unavailable(obj_id player)
    {
        if (here(player) && isPlayer(player))
            sendSystemMessage(player, "This action could not finish. Check inventory space, permissions and the latest offer. Reopen this same counter to resume.", null);
    }
}
