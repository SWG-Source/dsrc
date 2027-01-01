package script.library;

import script.obj_id;
import script.library.outpost_ledger_counter.Offer;
import static script.library.outpost_ledger_counter.choose;
import static script.library.outpost_ledger_counter.notice;

/** Additional protected counter actions. The original game owners still
 * report kills, register contestants, post finish events and authorize sales. */
final class outpost_ledger_desk extends outpost_ledger
{
    private static final String RIDER = "outpost.ledgerReview.nextRider";
    private static final String READY = "outpost.ledgerReview.readyAt";

    private outpost_ledger_desk() {}

    static Offer quote(Book b, obj_id player, boolean secondary) throws InterruptedException
    {
        switch (b.entry.value("feature"))
        {
            case "M072":
                if (!b.owns("hunter", player) || b.is("recovered")) return null;
                if (b.is("lost")) return notice("Check spear", "The original spear was destroyed.");
                if (!b.is("recoverable"))
                    return notice("Check spear", "Recovery requires a confirmed kill of the recorded prey.");
                return new Offer("recoverSpear", "Recover your spear",
                    "Collect the original spear with " + b.count("wear") + " condition remaining?", b.object("spear"));
            case "M164": return project(b, player, secondary);
            case "M404": return freight(b, player);
            case "M408": return relay(b, player);
            default: return null;
        }
    }

    private static Offer project(Book b, obj_id player, boolean secondary) throws InterruptedException
    {
        if (secondary)
        {
            if (!same(player, getOwner(b.host)) || !(b.is("collecting") || b.is("receiving"))) return null;
            return new Offer("cancelArch", "Review arch cancellation",
                "Close this project and let each contributor reclaim their deposits? A final contribution already received completes the arch instead.",
                b.object("arch"));
        }
        if (b.is("cancelled"))
        {
            for (int i = 0; i < b.count("entries"); ++i)
                if (b.owns("donor." + i, player) && !b.has("moved.refund" + i) &&
                    (!b.has("move") || ("refund" + i).equals(b.value("move"))))
                    return new Offer("refund", "Reclaim arch contribution",
                        "Collect your original " + b.count("amount." + i) + " " +
                        ("metal".equals(b.value("kind." + i)) ? "metal units" : "support pieces") + "?",
                        b.object("item." + i), Integer.toString(i));
            return null;
        }
        if (b.is("complete"))
        {
            outpost_ledger_goods.finishedArch(b.entry.id, b.host);
            return notice("Check finished arch", "The arch is complete. The project holds " +
                b.count("metal") + " metal units and " + b.count("parts") + " support pieces.");
        }
        if (!b.current()) return null;
        if (b.is("receiving"))
        {
            if (!b.owns("builder", player)) return null;
            return new Offer("contribute", "Resume arch contribution",
                "Finish the recorded deposit of " + b.count("agreed") +
                ("metal".equals(b.value("material")) ? " metal units?" : " support pieces?"),
                b.object("deposit"), b.value("material"));
        }
        b.phase("empty", "collecting");
        obj_id owner = getOwner(b.host);
        if (!here(owner) || !isPlayer(owner) || getGuildId(owner) <= 0 || getGuildId(owner) != getGuildId(player))
            return null;
        obj_id arch = b.is("empty") ? choose(b.host, b.terms.value("arch"), false) : b.object("arch");
        if (!isIdValid(arch)) return null;
        stock(arch, b.host, b.terms.value("arch"));
        int metal = b.terms.num("units") - (b.has("metal") ? b.count("metal") : 0);
        int parts = b.terms.num("pieces") - (b.has("parts") ? b.count("parts") : 0);
        String remaining = "Remaining materials are " + metal + " metal units and " + parts + " support pieces. ";
        if (b.has("entries") && b.count("entries") >= 32)
            return notice("Review arch project", remaining + "The deposit register is full. Ask the owner to reconcile it.");
        obj_id bag = inventory(player), found = null;
        obj_id[] contents = getContents(bag);
        boolean resource = false;
        int quantity = 0;
        if (contents != null) for (obj_id item : contents)
        {
            if (!here(item) || !same(getContainedBy(item), bag) || !isObjectPersisted(item) || isInSecureTrade(item)) continue;
            boolean ore = isResourceContainer(item) && same(b.terms.object("metal"), getResourceContainerResourceType(item));
            if (!ore && !b.terms.value("support").equals(getTemplateName(item))) continue;
            int units = ore ? getResourceContainerQuantity(item) : Math.max(1, getCount(item));
            if (units <= 0 || units > (ore ? metal : parts)) continue;
            if (isIdValid(found))
                return notice("Choose one contribution", remaining + "Keep just one eligible stack directly in your inventory.");
            found = item;
            resource = ore;
            quantity = units;
        }
        if (!isIdValid(found))
            return notice("Review arch project", remaining + "Bring one approved stack that fits the remaining amount.");
        tradeable(found);
        return new Offer("contribute", "Review arch contribution",
            remaining + "Deposit your full stack of " + quantity + (resource ? " metal units" : " support pieces") +
            "? Completion commits the materials permanently. Cancellation lets you collect this stack here.",
            found, (resource ? "metal" : "parts") + "/" + code(arch) + "/" + code(owner) + "/" + getGuildId(owner));
    }

    private static Offer freight(Book b, obj_id player) throws InterruptedException
    {
        if (!b.owns("owner", player) || b.is("unloaded")) return null;
        if (!b.is("loaded") && !b.is("unloading"))
            return notice("Inspect your freight", "The existing deposit or transfer must settle before this load can move.");
        obj_id device = b.object("device");
        obj_id crawler = callable.getCDCallable(device);
        if (!here(crawler) || !same(device, callable.getCallableCD(crawler)) ||
            !b.value("factory").equals(getTemplateName(b.host)))
            return notice("Inspect your freight", "Your " + b.count("units") +
                " ore units remain assigned to you. Bring the original crawler to its registered factory.");
        withinReach(player, crawler);
        return new Offer("unload", "Unload your ore",
            "Return all " + b.count("units") + " ore units to your inventory? Unloading cancels any pending buyer permission.",
            crawler, code(device) + "/" + b.value("cargo"));
    }

    private static String relayKey(Book b)
    {
        return code(b.host) + "/" + outpost_release.release() + "/" + b.entry.fingerprint + "/" + b.version;
    }

    /** A rider's nomination is transient. Only the confirmed journal holder
     * can pass the leg. Both characters must still be present at the station. */
    private static obj_id candidate(Book b) throws InterruptedException
    {
        if (!utils.hasScriptVar(b.host, RIDER)) return null;
        obj_id rider = utils.getObjIdScriptVar(b.host, RIDER);
        if (!here(rider) || !utils.hasScriptVar(rider, READY) ||
            !relayKey(b).equals(utils.getStringScriptVar(rider, READY)) || getGuildId(rider) != b.count("guild"))
            return null;
        try { peaceful(rider); withinReach(rider, b.host); }
        catch (IllegalArgumentException unavailable) { return null; }
        return rider;
    }

    private static Offer relay(Book b, obj_id player) throws InterruptedException
    {
        if (b.is("empty") || b.is("closed")) return null;
        if (b.is("finished") || b.is("returning"))
            return b.owns("owner", player) ? new Offer("returnRelay", "Collect transponder",
                "Return the original transponder to your inventory and close the relay entry?", b.object("baton")) : null;
        if (getGuildId(player) <= 0 || getGuildId(player) != b.count("guild")) return null;
        if (b.is("depositing")) return notice("Check relay", "The original transponder deposit needs confirmation.");
        String leg = "Leg " + b.count("leg") + " of " + b.count("legs") + ". ";
        if (b.is("racing"))
            return notice("Check relay", leg + (b.owns("holder", player) ?
                "You hold the active leg." : "The confirmed rider still holds this leg."));
        if (!b.current() || !b.is("handoff")) return null;
        obj_id next = candidate(b);
        if (b.owns("holder", player))
        {
            if (!isIdValid(next)) return notice("Check relay handoff",
                leg + "Ask the next guild rider to request the handoff here. You still hold the transponder.");
            return new Offer("passRelay", "Review relay handoff",
                leg + "Pass the next leg to " + getPlayerName(next) + "? You will no longer hold the transponder.", next);
        }
        if (same(player, next)) return new Offer("requestRelay", "Withdraw handoff request",
            "Withdraw your request for the next leg? The current rider keeps the transponder.", player, "withdraw");
        return new Offer("requestRelay", "Request next relay leg", leg +
            "Offer to take the next leg? The current rider must confirm here. Only the latest request is shown.",
            player, isIdValid(next) ? code(next) : "-");
    }

    static String apply(Book b, obj_id player, Offer offer) throws InterruptedException
    {
        String id = b.entry.id;
        obj_id item = offer.item;
        switch (offer.action)
        {
            case "recoverSpear":
                outpost_ledger_goods.recoverSpear(id, b.host, player, b.host);
                return "Your original spear is back in your inventory.";
            case "refund":
                outpost_ledger_goods.recoverDeposit(id, b.host, player, Integer.parseInt(offer.detail));
                return "Your original contribution was returned. Check this project again for any other deposits.";
            case "cancelArch":
                return "complete".equals(outpost_ledger_goods.cancelArch(id, b.host, player, b.version).state)
                    ? "The final deposit completed the arch." : "The project closed. Contributors can collect their own deposits.";
            case "contribute":
                boolean metal = offer.detail.equals("metal") || offer.detail.startsWith("metal/");
                obj_id arch = b.is("empty") ? choose(b.host, b.terms.value("arch"), false) : b.object("arch");
                int amount = b.is("receiving") ? b.count("agreed") :
                    metal ? getResourceContainerQuantity(item) : Math.max(1, getCount(item));
                Receipt result = outpost_ledger_goods.contribute(id, b.host, player, item, metal, amount, arch, b.version);
                return "complete".equals(result.state) ? "Your contribution completed the arch." : "Your contribution is recorded.";
            case "unload":
                outpost_ledger_custody.unloadFreight(id, b.host, b.object("device"), item, player, b.host);
                return "The original ore stack is in your inventory.";
            case "requestRelay":
                if ("withdraw".equals(offer.detail))
                {
                    utils.removeScriptVar(player, READY);
                    utils.removeScriptVar(b.host, RIDER);
                    return "Your handoff request was withdrawn.";
                }
                need(utils.setScriptVar(player, READY, relayKey(b)) && utils.setScriptVar(b.host, RIDER, player),
                    "The station could not confirm this request.");
                return "Stay by the station. The current rider must confirm the handoff.";
            case "passRelay":
                outpost_ledger_routes.passRelay(id, b.host, player, item, b.object("baton"), b.version);
                utils.removeScriptVar(b.host, RIDER);
                utils.removeScriptVar(item, READY);
                sendSystemMessage(item, "You hold the next leg of this guild relay.", null);
                return "Handoff confirmed. The next rider now holds the active leg.";
            case "returnRelay":
                outpost_ledger_routes.closeRelay(id, b.host, b.version, false);
                return "The relay is closed and your original transponder is back in your inventory.";
            default: throw new IllegalArgumentException("Unknown counter action.");
        }
    }
}
