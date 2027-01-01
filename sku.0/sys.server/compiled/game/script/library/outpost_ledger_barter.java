package script.library;

import script.dictionary;
import script.obj_id;
import script.library.outpost_ledger_payment.Visit;

/** Each participant exposes only the item they select. Invitations are
 * transient. Only a proposal with both items enters the durable register. */
final class outpost_ledger_barter extends outpost_ledger
{
    private static final String SENT = "outpost.ledgerReview.sent";
    private static final String RECEIVED = "outpost.ledgerReview.received";

    private outpost_ledger_barter() {}

    private static dictionary invitation(Visit v, boolean sent) throws InterruptedException
    {
        String key = sent ? SENT : RECEIVED;
        if (!utils.hasScriptVar(v.player, key)) return null;
        dictionary offer = utils.getDictionaryScriptVar(v.player, key);
        if (offer == null || !outpost_ledger_payment.matches(v.b, offer) ||
            !same(v.player, offer.getObjId(sent ? "left" : "right"))) return null;
        obj_id peer = offer.getObjId(sent ? "right" : "left");
        String opposite = sent ? RECEIVED : SENT;
        if (!here(peer) || !utils.hasScriptVar(peer, opposite)) return null;
        dictionary mirror = utils.getDictionaryScriptVar(peer, opposite);
        if (mirror == null || !outpost_ledger_payment.matches(v.b, mirror) ||
            !offer.getString("token").equals(mirror.getString("token"))) return null;
        return offer;
    }

    static void takeInvitation(Visit v) throws InterruptedException
    {
        dictionary offer = invitation(v, false);
        need(offer != null, "Review the current invitation.");
        v.d.put("invite", offer.getString("token"));
    }

    private static dictionary current(Visit v) throws InterruptedException
    {
        dictionary offer = invitation(v, "withdraw".equals(v.action()));
        need(offer != null && offer.getString("token").equals(v.d.getString("invite")),
            "That invitation changed.");
        return offer;
    }

    private static String name(obj_id p) { return outpost_ledger_payment.name(p); }

    private static String item(obj_id player, obj_id item, String template) throws InterruptedException
    {
        stock(item, directInventory(player, item), template);
        tradeable(item);
        return outpost_ledger_payment.describe(item);
    }

    private static String pair(Book b, obj_id left, obj_id right, obj_id first, obj_id second, int price)
        throws InterruptedException
    {
        peaceful(left);
        peaceful(right);
        withinReach(left, b.host);
        withinReach(right, b.host);
        need(!same(left, right) && price > 0 && price <= b.terms.num("limit"), "Review the original traders and amount.");
        return name(left) + " gives " + item(left, first, b.terms.value("offer")) + " and " + price +
            " bank credits.\n" + name(right) + " gives " + item(right, second, b.terms.value("exchange")) + ".";
    }

    static String menu(Visit v) throws InterruptedException
    {
        Book b = v.b;
        if (b.is("empty"))
        {
            dictionary pending = invitation(v, false);
            dictionary sent = invitation(v, true);
            if (pending != null)
            {
                v.add("join", "Choose my item for " + name(pending.getObjId("left")));
                v.add("decline", "Decline their invitation");
            }
            if (sent != null) v.add("withdraw", "Withdraw invitation to " + name(sent.getObjId("right")));
            else v.add("invite", "Invite a nearby trader");
            String details = pending == null ? "" : name(pending.getObjId("left")) + " offers " + pending.getString("itemName") +
                " and " + pending.getInt("price") + " bank credits.\n";
            return details + "Exchange a " + outpost_ledger_payment.itemName(b.terms.value("offer")) +
                " and up to " + b.terms.num("limit") + " credits for a " +
                outpost_ledger_payment.itemName(b.terms.value("exchange")) + ". Both traders review the final offer.";
        }
        boolean left = b.owns("left", v.player);
        if (!left && !b.owns("right", v.player)) return "This vault belongs to another pair of traders.";
        if (b.pending()) return "Both items are held. The previous bank request is still pending.";
        if (b.is("offered"))
        {
            boolean consented = b.has(left ? "acceptedLeft" : "acceptedRight");
            if (!consented && b.current()) v.add("agree", "Review both bundles and approve");
            if (b.current()) v.add(left ? "editLeft" : "editRight", "Replace my offer and clear both approvals");
            v.add("stopBarter", "Cancel this offer");
            return "Offer " + b.value("offer") + " with " + name(b.object(left ? "right" : "left")) +
                ". " + (consented ? "Your approval is recorded. Awaiting your partner." :
                "Any change requires both of you to approve again.");
        }
        if (b.is("accepted"))
        {
            if (b.has("paid.credits")) v.add("settleBarter", "Finalize the paid exchange");
            else
            {
                if (left) v.add("settleBarter", "Resume the agreed exchange and payment");
                v.add("stopBarter", "Return original items and cancel");
            }
            return b.has("paid.credits") ? "The bank accepted the payment. Finish recording both claims." :
                "Both approved. Payment is unconfirmed and no request is outstanding.";
        }
        if (b.is("exchanged") || b.is("returned"))
        {
            if (b.has("claimed." + (left ? "left" : "right"))) return "Your barter claim is settled.";
            v.add("takeBarter", b.is("returned") ? "Recover my original" : "Collect my new item");
            return b.is("returned") ? "The transaction was reversed." : "Payment was accepted. Each participant has a separate claim.";
        }
        return "The offer was cancelled.";
    }

    static String question(Visit v) throws InterruptedException
    {
        Book b = v.b;
        switch (v.action())
        {
            case "invite":
                peaceful(v.other());
                withinReach(v.other(), b.host);
                need(v.d.getString("first").equals(getPlayerName(v.other())), "The named trader changed.");
                return "Invite " + name(v.other()) + " to trade for your " +
                    item(v.player, v.item(), b.terms.value("offer")) + " and " + v.amount() +
                    " credits? Nothing moves until you both approve the specific exchange.";
            case "join":
            {
                dictionary i = current(v);
                obj_id left = i.getObjId("left");
                obj_id offered = i.getObjId("offered");
                need(i.getString("itemName").equals(item(left, offered, b.terms.value("offer"))),
                    "The original item changed.");
                return pair(b, left, v.player, offered, v.item(), i.getInt("price")) +
                    "\nRegister this proposal? Each trader must still approve.";
            }
            case "withdraw":
            case "decline":
            {
                boolean sent = "withdraw".equals(v.action());
                dictionary i = invitation(v, sent);
                need(i != null, "The invitation has ended.");
                if (!v.d.containsKey("invite")) v.d.put("invite", i.getString("token"));
                current(v);
                return "End this invitation with " + name(i.getObjId(sent ? "right" : "left")) + "? No property has moved.";
            }
            case "agree":
            case "editLeft":
            case "editRight":
                boolean left = "editLeft".equals(v.action()), right = "editRight".equals(v.action());
                return pair(b, b.object("left"), b.object("right"), left ? v.item() : b.object("offered"),
                    right ? v.item() : b.object("requested"), left ? v.amount() : b.count("credits")) +
                    (left || right ? "\nReplace offer " + b.value("offer") + " and clear both approvals?" :
                        "\nApprove offer " + b.value("offer") + "? The second approval secures both items and starts payment.");
            case "stopBarter":
                return "Cancel unpaid offer " + b.value("offer") + "? Deposited items will be released to their original owners.";
            case "settleBarter":
                return b.has("paid.credits") ? "Record the two existing claims for paid offer " + b.value("offer") + "?" :
                    "Resume offer " + b.value("offer") + " using the same items #" + b.value("offered") + " and #" +
                    b.value("requested") + " and pay " + b.value("credits") + " bank credits to " + name(b.object("right")) + "?";
            case "takeBarter":
                return "Collect item #" + b.value(b.owns("left", v.player) == b.is("returned") ? "offered" : "requested") +
                    " from offer " + b.value("offer") + "?";
            default: throw new IllegalArgumentException("Review the exchange.");
        }
    }

    static String commit(Visit v) throws InterruptedException
    {
        Book b = v.b;
        String id = b.entry.id;
        obj_id other = null;
        Receipt result;
        switch (v.action())
        {
            case "invite":
            {
                dictionary invite = new dictionary();
                invite.put("entry", id);
                invite.put("pin", b.entry.fingerprint);
                invite.put("host", b.host);
                invite.put("release", outpost_release.release());
                invite.put("revision", Long.toString(b.version));
                invite.put("left", v.player);
                invite.put("right", v.other());
                invite.put("offered", v.item());
                invite.put("price", v.amount());
                invite.put("itemName", outpost_ledger_payment.describe(v.item()));
                invite.put("token", code(v.player) + "/" + code(v.other()) + "/" + v.d.getInt("page") + "/" + now());
                need(utils.setScriptVar(v.player, SENT, invite) && utils.setScriptVar(v.other(), RECEIVED, invite),
                    "Reopen both sides of the invitation.");
                sendSystemMessage(v.other(), name(v.player) + " invited you to barter. Review it on the nearby vault.", null);
                return "Invitation sent. Both approvals will be required.";
            }
            case "withdraw":
            case "decline":
            case "join":
            {
                dictionary i = current(v);
                obj_id left = i.getObjId("left"), right = i.getObjId("right");
                if ("join".equals(v.action()))
                {
                    outpost_ledger_trade.offerBarter(id, b.host, v.player, left, right, i.getObjId("offered"), v.item(),
                        i.getInt("price"), b.version);
                    sendSystemMessage(left, "A barter proposal is ready. Review both items and credits at the vault.", null);
                }
                utils.removeScriptVar(left, SENT);
                utils.removeScriptVar(right, RECEIVED);
                return "join".equals(v.action()) ? "Proposal recorded. Reopen the vault to approve or edit it." : "Invitation closed.";
            }
            case "editLeft":
            case "editRight":
                boolean left = "editLeft".equals(v.action());
                outpost_ledger_trade.offerBarter(id, b.host, v.player, b.object("left"), b.object("right"),
                    left ? v.item() : b.object("offered"), left ? b.object("requested") : v.item(),
                    left ? v.amount() : b.count("credits"), b.version);
                return "The updated offer needs both approvals.";
            case "agree":
                result = outpost_ledger_trade.acceptBarter(id, b.host, v.player, b.number("offer"));
                break;
            case "stopBarter":
            case "settleBarter":
                result = outpost_ledger_trade.settleBarter(id, b.host, v.player, b.number("offer"), "stopBarter".equals(v.action()));
                break;
            case "takeBarter":
                outpost_ledger_trade.claimBarter(id, b.host, v.player);
                return "Your claim is settled.";
            default: throw new IllegalArgumentException("Review the exchange.");
        }
        other = b.object(b.owns("left", v.player) ? "right" : "left");
        if (here(other) && isPlayerConnected(other))
            sendSystemMessage(other, "Your barter receipt changed. Review the vault for your next step.", null);
        if (result.waitingForBank) return "Both items are held. Reopen this vault for the bank response.";
        if ("offered".equals(result.state)) return "Your approval is recorded. Your partner can review this offer.";
        if ("cancelled".equals(result.state)) return "The offer was cancelled before custody changed.";
        if ("returned".equals(result.state)) return "The exchange was reversed. Collect any original item still in the vault.";
        if ("exchanged".equals(result.state)) return "The exchange settled. Reopen the vault for your claim.";
        return "The exchange is held. Reopen it to check payment or cancel.";
    }
}
