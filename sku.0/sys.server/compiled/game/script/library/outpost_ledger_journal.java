package script.library;

import script.dictionary;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Private wearer and carried-item controls. The server reconstructs the
 * decision from the same host and menu slot at every confirmation. */
public abstract class outpost_ledger_journal extends outpost_ledger_counter
{
    private static final int[] SLOTS = {
        menu_info_types.SERVER_MENU27, menu_info_types.SERVER_MENU28, menu_info_types.SERVER_MENU29,
        menu_info_types.SERVER_MENU30, menu_info_types.SERVER_MENU31, menu_info_types.SERVER_MENU32,
        menu_info_types.SERVER_MENU33, menu_info_types.SERVER_MENU34
    };
    private static final String[] FEATURES = {"M035","M062","M064","M087","M098","M124","M271","M430"};
    private static final String PREFIX = "outpost.ledgerJournal.";
    private static final String RECEIVER = "outpost.ledgerReview.pass";
    private static final String EXPIRY = "outpost.ledgerReview.wardrobe";
    private static final int CARD = menu_info_types.SERVER_MENU27;
    private static final int ROBE = menu_info_types.SERVER_MENU29;

    static int[] slots() { return SLOTS.clone(); }

    private static String feature(int slot)
    {
        for (int i = 0; i < SLOTS.length; ++i) if (SLOTS[i] == slot) return FEATURES[i];
        return null;
    }

    protected static boolean slot(int slot) { return feature(slot) != null; }

    protected static boolean installed(obj_id self, int slot)
    {
        String feature = feature(slot);
        return feature != null && hasObjVar(self, PREFIX + feature);
    }

    static Book open(obj_id self, int slot) throws InterruptedException
    {
        String feature = feature(slot);
        need(feature != null && hasScript(self, "outpost.ledger.journal") && !hasScript(self, "outpost.ledger.counter"),
            "Restore the registered journal host.");
        boolean carried = "M035".equals(feature) || "M064".equals(feature) || "M098".equals(feature);
        need(isPlayer(self) != carried, "Wrong journal owner.");
        Entry rule = outpost_extension.require(binding(self, PREFIX + feature), feature);
        return new Book(rule, self);
    }

    static Offer quote(Book b, obj_id player, int slot) throws InterruptedException
    {
        String feature = b.entry.value("feature");
        need(feature.equals(feature(slot)), "Review the original entry.");
        if (isPlayer(b.host) && !same(b.host, player)) return null;
        actor(player);
        switch (feature)
        {
            case "M035": return card(b, player);
            case "M062": return costume(b, player);
            case "M064":
                if (!b.owns("guest", player) || !(b.is("borrowed") || b.is("returning")) ||
                    !(same(player, getContainedBy(b.host)) || same(inventory(player), getContainedBy(b.host)))) return null;
                return new Offer("robe", "Return ceremony robe",
                    "End this loan and return the original robe? If the wardrobe is unavailable, the robe stays reserved until it can return.",
                    b.host);
            case "M087":
                if (b.is("empty")) return null;
                if (!b.current() || b.is("reselect")) return notice("Review sensor selection",
                    "Select a new set through the equipment service before restoring power.");
                if (b.is("off")) return notice("Review sensor selection", "No sensors are selected.");
                return notice("Review sensor selection", "Your saved selection draws " + b.count("draw") +
                    " units. Current power depends on the installed cell and its confirmed repair capacity.");
            case "M098": return milk(b, player);
            case "M124":
                if (b.is("empty")) return null;
                if (b.is("channeling"))
                    return new Offer("end", "Stop Force channel", "End this channel without sending any Force power?", b.object("ally"));
                if (b.is("transferred")) return notice("Check Force channel",
                    "Your last confirmed transfer sent " + b.count("applied") + " Force power.");
                return notice("Check Force channel", b.is("movingPower") ?
                    "The last transfer needs review. Wait for the original result." : "This channel ended without a transfer.");
            case "M271":
                if (b.is("empty")) return null;
                if (b.is("reserved")) return new Offer("release", "Release relic reservation",
                    "Release the use held for draft " + b.value("draft") +
                    "? You must reserve again before publishing. This does not return a physical relic.", null, b.value("draft"));
                if (b.is("depositing") || b.is("publishing"))
                    return notice("Check relic record", "The current relic operation needs confirmation in the quest builder.");
                return notice("Check relic record", "Your register records " + (b.has("spent") ? b.count("spent") : 0) +
                    " published uses this revision. No draft currently holds a use.");
            case "M430":
                if (b.is("empty")) return null;
                if (b.is("reserved")) return new Offer("cancelFit", "Cancel ship refit",
                    "Release the uncommitted " + b.value("chassis") + " preset? Its components will stay in place.", b.object("ship"));
                return notice("Review ship refit", b.is("refitted") ? "The approved preset was installed." :
                    b.is("restored") ? "The patrol fit was restored." : b.is("cancelled") ? "The reservation was cancelled." :
                    "Resolve the interrupted refit at the original terminal before launching.");
            default: return null;
        }
    }

    private static Offer costume(Book b, obj_id player) throws InterruptedException
    {
        peaceful(player);
        if (b.is("changing") || b.is("restoring"))
            return new Offer("recover", "Recover rehearsal clothes",
                "Resume restoring the original pieces to their recorded slots? Leave enough space for every costume piece.", null);
        if (!b.current()) return null;
        String[] templates = b.terms.list("wearables"), slots = b.terms.list("slots");
        obj_id bag = inventory(player);
        StringBuilder choices = new StringBuilder();
        java.util.Set<obj_id> pieces = new java.util.HashSet<>();
        for (int i = 0; i < templates.length; ++i)
        {
            obj_id piece = choose(bag, templates[i], false);
            if (!isIdValid(piece) || !pieces.add(piece))
                return notice("Review costume", "Keep one distinct approved piece for each slot directly in your inventory. No clothing was moved.");
            obj_id worn = getObjectInSlot(player, slots[i]);
            if (installed(piece, ROBE) || isIdValid(worn) && installed(worn, ROBE))
                return notice("Review costume", "Return the ceremony robe before switching this outfit.");
            choices.append(code(piece)).append('/').append(isIdValid(worn) ? code(worn) : "-").append(',');
        }
        return new Offer("costume", "Review stage costume", "Change " + slots.length +
            " approved clothing slots? Current pieces need space in your inventory.", bag, choices.toString());
    }

    private static Offer milk(Book b, obj_id player) throws InterruptedException
    {
        if (!b.has("expires")) return null;
        obj_id bag = inventory(player);
        if (!same(bag, getContainedBy(b.host))) withinReach(player, b.host);
        long units = 0;
        int portions = 0;
        for (String key : b.rows.keySet())
        {
            if (!key.startsWith("units.")) continue;
            obj_id item = ref(key.substring(6));
            if (!here(item) || !same(bag, getContainedBy(item)) || isInSecureTrade(item)) continue;
            int amount = outpost_ledger_goods.checkedMilkQuantity(b, item);
            if (amount <= 0 || amount != b.count(key)) return notice("Check milk batch",
                "A portion changed. Verify the original split with the crafting service.");
            ++portions;
            units += amount;
        }
        if (portions == 0) return null;
        long left = b.number("expires") - now();
        String age = b.is("sour") || left <= 0 ? "The entire batch has soured." :
            "This batch is still fresh. Freshness is checked again when crafting commits.";
        return notice("Check milk batch", "You hold " + units + " units in " + portions + " direct inventory portions. " + age);
    }

    private static Offer card(Book b, obj_id holder) throws InterruptedException
    {
        directInventory(holder, b.host);
        peaceful(holder);
        if (!b.current()) return null;
        matchingTemplate(b.host, b.terms.value("card"));
        if (b.is("empty"))
        {
            if (now() >= b.terms.num("until")) return notice("Check invitation", "The invitation has expired.");
            obj_id guest = getIntendedTarget(holder);
            if (!here(guest) || !isPlayer(guest) || same(holder, guest))
                return notice("Choose a guest", "Target a nearby friend, then reopen this invitation.");
            withinReach(holder, guest);
            return new Offer("invite", "Register guest", "Name " + getPlayerName(guest) +
                " as the guest on this invitation? Keep the card with you at the approved gate.", guest);
        }
        if (!b.owns("holder", holder)) return null;
        if (b.has("guestUsed") || now() >= b.number("until"))
            return notice("Check invitation", b.has("guestUsed") ? "The guest admission was used." : "The invitation has expired.");
        obj_id guest = b.object("guest"), next = getIntendedTarget(holder);
        if (!here(guest) || !here(next) || !isPlayer(next) || same(holder, next) || same(guest, next))
            return notice("Check guest pass", "Keep the current guest nearby and target a different friend to request a transfer. Both must confirm.");
        together(holder, guest, next);
        return new Offer("offer", "Request pass transfer", "Ask " + getPlayerName(guest) + " to offer the unused guest admission to " +
            getPlayerName(next) + "? The current guest keeps it until the recipient accepts.", next, code(guest));
    }

    private static void together(obj_id holder, obj_id guest, obj_id next)
    {
        actor(guest);
        actor(next);
        withinReach(holder, guest);
        withinReach(holder, next);
    }

    private static void prompt(Book b, obj_id next, boolean accept) throws InterruptedException
    {
        obj_id guest = b.object("guest"), target = accept ? next : guest;
        String question = accept ? "Accept the unused guest admission from " + getPlayerName(guest) + "?" :
            "Offer your unused guest admission to " + getPlayerName(next) + "? You keep it until they accept.";
        int page = sui.msgbox(b.host, target, question, sui.YES_NO, "Guest pass", "outpostPassChoice");
        need(page >= 0, "Reopen the original invitation.");
        dictionary ticket = new dictionary();
        ticket.put("page", page);
        ticket.put("card", b.host);
        ticket.put("target", target);
        ticket.put("next", next);
        ticket.put("pin", b.entry.fingerprint);
        ticket.put("release", outpost_release.release());
        ticket.put("version", Long.toString(b.version));
        ticket.put("accept", accept ? 1 : 0);
        need(utils.setScriptVar(target, RECEIVER, ticket), "Request a fresh guest decision.");
    }

    protected static void passChoice(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || !params.containsKey("pageId")) return;
        obj_id actor = sui.getPlayerId(params);
        if (!here(actor) || !utils.hasScriptVar(actor, RECEIVER)) return;
        dictionary d = utils.getDictionaryScriptVar(actor, RECEIVER);
        if (d == null || !same(self, d.getObjId("card")) || !same(actor, d.getObjId("target")) ||
            params.getInt("pageId") != d.getInt("page") || !utils.removeScriptVar(actor, RECEIVER) ||
            sui.getIntButtonPressed(params) != sui.BP_OK) return;
        Book b = open(self, CARD);
        need(b.entry.fingerprint.equals(d.getString("pin")) && outpost_release.release().equals(d.getString("release")) &&
            Long.toString(b.version).equals(d.getString("version")),
            "The invitation changed.");
        obj_id holder = b.object("holder"), guest = b.object("guest"), next = d.getObjId("next");
        directInventory(holder, self);
        peaceful(holder);
        together(holder, guest, next);
        if (d.getInt("accept") == 0)
        {
            need(same(actor, guest), "Only the current guest can offer the pass.");
            outpost_ledger_custody.offerPass(b.entry.id, self, actor, next, b.version);
            prompt(open(self, CARD), next, true);
            return;
        }
        need(same(actor, next), "Only the named recipient can accept.");
        outpost_ledger_custody.acceptPass(b.entry.id, self, next, b.version);
        sendSystemMessage(next, "The unused guest admission now belongs to you.", null);
        sendSystemMessage(guest, "Your guest pass was transferred.", null);
        sendSystemMessage(holder, "The new guest has accepted the pass.", null);
    }

    static String apply(Book b, obj_id player, Offer offer) throws InterruptedException
    {
        String id = b.entry.id;
        switch (offer.action)
        {
            case "invite":
                outpost_ledger_custody.inviteGuest(id, b.host, player, offer.item);
                return "Invitation registered. Keep your card for the approved gate.";
            case "offer":
                prompt(b, offer.item, false);
                return "The current guest must confirm the offer before the recipient can accept.";
            case "costume":
                // The item string was rebuilt from current direct inventory
                // and compared with the server-held ticket before dispatch.
                String[] keys = offer.detail.split(",");
                obj_id[] pieces = new obj_id[keys.length];
                for (int i = 0; i < keys.length; ++i) pieces[i] = ref(keys[i].substring(0, keys[i].indexOf('/')));
                Receipt current = outpost_ledger_fit.changeCostume(id, player, b.version, pieces);
                return "dressed".equals(current.state) ? "Your stage costume is equipped." : "The original outfit was restored.";
            case "recover":
                outpost_ledger_fit.recoverCostume(id, player);
                return "Your original rehearsal clothes were restored.";
            case "robe":
                return "returned".equals(outpost_ledger_custody.reconcileRobe(id, b.host, true, player).state)
                    ? "The original robe is back in the wardrobe." : "The robe is held for return. Revisit the wardrobe.";
            case "end":
                outpost_ledger_fit.resolveChannel(id, player, b.version, false);
                return "The channel ended without a transfer.";
            case "release":
                outpost_ledger_goods.discardRelic(id, player, offer.detail, b.version);
                return "This draft no longer holds the relic use.";
            case "cancelFit":
                outpost_ledger_ship.recoverRefit(id, player, b.version);
                return "The reservation was released. Your ship was left in place.";
            default: throw new IllegalArgumentException("Unknown journal action.");
        }
    }

    /** Native movement is permitted for the exact persisted route or the
     * current wearer's equip/unequip pair. No other recipient can take a loan. */
    protected static boolean robeMove(obj_id self, obj_id destination, obj_id transferer) throws InterruptedException
    {
        if (!installed(self, ROBE) || isPlayer(self)) return true;
        Book b = open(self, ROBE);
        obj_id source = getContainedBy(self);
        if (!isIdValid(destination) || !isIdValid(source)) return false;
        if (b.has("move") && b.has("route") && (!isIdValid(transferer) || !isPlayer(transferer)))
            return b.value("route").equals(code(self) + ":" + code(source) + ":" + code(destination));
        if (b.owns("guest", source) && b.owns("bag", destination)) return true;
        return b.owns("bag", source) && b.owns("guest", destination) &&
            outpost_ledger_custody.mayWearRobe(b.entry.id, self, destination, b.value("slot"));
    }

    protected static void robeDue(obj_id self, dictionary message) throws InterruptedException
    {
        if (!installed(self, ROBE)) return;
        if (message != null && (!message.isString("stamp") || !utils.hasScriptVar(self, EXPIRY) ||
            !message.getString("stamp").equals(utils.getStringScriptVar(self, EXPIRY)) ||
            !utils.removeScriptVar(self, EXPIRY))) return;
        Book b = open(self, ROBE);
        if (!b.has("guest") || b.is("returned")) return;
        long remaining = b.number("until") - now();
        if (remaining <= 0 || !b.current() || b.is("returning"))
        {
            outpost_ledger_custody.reconcileRobe(b.entry.id, self, false, b.object("guest"));
            return;
        }
        String stamp = b.entry.fingerprint + "/" + b.version;
        if (utils.hasScriptVar(self, EXPIRY) && stamp.equals(utils.getStringScriptVar(self, EXPIRY))) return;
        dictionary ticket = new dictionary();
        ticket.put("stamp", stamp);
        if (!utils.setScriptVar(self, EXPIRY, stamp) || !messageTo(self, "outpostRobeDue", ticket, (float)remaining, false))
        {
            utils.removeScriptVar(self, EXPIRY);
            throw new IllegalStateException("Review this wardrobe's expiry timer.");
        }
    }
}
