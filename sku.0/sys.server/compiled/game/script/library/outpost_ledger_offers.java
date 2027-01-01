package script.library;

import script.obj_id;
import script.library.outpost_ledger_payment.Visit;

/** Per-role views of the existing registers. Never send an entire receipt,
 * another player's inventory or a bank callback dictionary to a window. */
final class outpost_ledger_offers extends outpost_ledger
{
    private static final String WAIT = "The bank request is still pending. Reopen this counter to check the same receipt.";

    private outpost_ledger_offers() {}

    static long floor(Book b)
    {
        return b.has("price") ? b.number("price") + 1 : b.number("minimum");
    }

    private static String closes(int close)
    {
        return getCalendarTimeStringGMT(close) + " GMT";
    }

    private static String itemName(Book b, String field)
    {
        return outpost_ledger_payment.itemName(b.terms.value(field));
    }

    private static String name(obj_id who) { return outpost_ledger_payment.name(who); }

    private static String auction(Visit v)
    {
        Book b = v.b;
        if (b.is("empty"))
        {
            if (now() >= b.terms.num("close")) return "The listing period has ended.";
            v.add("list", "Choose a pearl to deposit");
            return "The vault keeps the listed " + itemName(b, "lot") + " until the auction closes at " +
                closes(b.terms.num("close")) + ". Opening price " + b.terms.num("minimum") + " credits.";
        }
        if (b.pending()) return WAIT;
        if (b.is("depositing"))
        {
            if (b.owns("seller", v.player)) v.add("listAgain", "Resume the recorded pearl deposit");
            return "The original pearl deposit is incomplete.";
        }
        if (b.is("reserving") || b.is("releasing") || b.is("open") && now() >= b.number("close"))
        {
            v.add("settle", "Continue settlement");
            return "Check the funded offer, release an earlier hold or close the auction. No new bid will be placed.";
        }
        if (b.is("open"))
        {
            if (b.current() && !b.owns("seller", v.player) && !b.owns("leader", v.player) && floor(b) <= Integer.MAX_VALUE)
                v.add("bid", "Enter my bid");
            return "Lot #" + b.value("lot") + " closes at " + closes(b.count("close")) + ". " +
                (b.has("price") ? "Funded bid " + b.value("price") + " credits." :
                    "Opening price " + b.value("minimum") + " credits.") +
                (b.owns("leader", v.player) ? " You lead." : b.owns("seller", v.player) ? " This is your listing." : "");
        }
        if (b.is("collect") && b.owns("recipient", v.player))
        {
            v.add("pearl", "Collect the pearl");
            return b.has("leader") ? "Your funded bid won." : "Your listing closed without a funded bid.";
        }
        if (b.owns("seller", v.player) && b.has("paid.sale"))
            return "The bank accepted the sale proceeds of " + b.value("price") + " credits for your pearl.";
        return "This auction is closed.";
    }

    private static long delivery(Book b)
    {
        long first = Long.MAX_VALUE;
        for (String field : b.rows.keySet())
            if (field.startsWith("stack.")) first = Math.min(first, Long.parseLong(field.substring(6)));
        need(first < Long.MAX_VALUE, "Check the delivery receipt.");
        return first;
    }

    private static String steel(Visit v)
    {
        Book b = v.b;
        if (b.is("empty"))
        {
            if (now() >= b.terms.num("close")) return "This purchase order has expired.";
            v.add("fund", "Review and fund the order");
            return "Request " + b.terms.num("units") + " units of resource #" + b.terms.value("steel") +
                " at " + b.terms.num("price") + " credits each through " + closes(b.terms.num("close")) + ".";
        }
        boolean buyer = b.owns("buyer", v.player);
        if (b.pending()) return WAIT;
        boolean expired = now() >= b.number("close");
        if (b.is("funding"))
        {
            if (b.has("paid.escrow") || expired) v.add("processSteel", "Check the original order");
            else if (buyer)
            {
                if (b.current()) v.add("retrySteel", "Review funding again");
                v.add("stopSteel", "Withdraw the unpaid order");
            }
            return b.has("paid.escrow") ? "Funding was accepted." : "The purchase order has no confirmed funding.";
        }
        if (b.is("receiving") && outpost_ledger_trade.unreceivedSteel(b))
        {
            boolean miner = b.owns("miner", v.player);
            if (miner && !expired) v.add("processSteel", "Resume my stack delivery");
            if (buyer || miner) v.add("releaseSteel", "Withdraw the unreceived delivery");
            return "The vault has not received the stack. No units have been deducted.";
        }
        if (b.is("receiving") || b.is("paying") || b.is("closing"))
        {
            if (buyer || b.owns("miner", v.player)) v.add("processSteel", "Continue the recorded settlement");
            return b.is("closing") ? "The unused balance awaits settlement." : "One delivery is being settled.";
        }
        if (buyer && b.count("stored") > 0) v.add("pickup", "Collect the next delivery");
        if (b.is("closed"))
            return buyer ? "Order closed. " + b.count("stored") + " uncollected deliveries." +
                (b.has("refund") ? " Refund submitted for " + b.value("refund") + " credits." : "") : "This order is closed.";
        if (b.is("open") && !b.has("move") && !b.has("moved.pickup"))
        {
            if (expired) v.add("processSteel", "Close the expired order");
            else if (buyer) v.add("stopSteel", "Cancel the remaining order");
            else if (b.current() && b.count("stored") < 24) v.add("fill", "Choose my steel stack");
        }
        return "Resource #" + b.value("type") + ". " + b.value("remaining") + " units remain at " +
            b.value("price") + " credits each. " + (expired ? "The order expired." :
            "Closes at " + closes(b.count("close")) + ".") +
            (b.count("stored") == 24 ? " The buyer must collect a delivery first." : "");
    }

    private static String remittance(Visit v)
    {
        Book b = v.b;
        if (b.is("empty"))
        {
            v.add("send", "Find a recipient by first name");
            return "One transfer of up to " + b.terms.num("limit") + " credits with a " +
                b.terms.num("fee") + " credit fee. Review the resolved recipient before committing.";
        }
        if (!b.owns("sender", v.player) && !b.owns("recipient", v.player)) return "This register is already assigned.";
        String order = "Order " + b.value("order") + ". ";
        if (b.pending()) return order + WAIT;
        if (b.is("sent")) return order + "The bank accepted a transfer of " + b.value("amount") +
            " credits to " + name(b.object("recipient")) + ". Check the destination balance before reporting a missing credit.";
        if (b.is("refunded")) return order + "The bank accepted the full return including the fee.";
        if (b.has("paid.debit"))
        {
            v.add("route", "Continue the recorded transfer or return");
            return order + "The original debit is confirmed. No new sender debit is needed.";
        }
        if (b.owns("sender", v.player) && b.current()) v.add("retrySend", "Review the original amount and recipient");
        return order + "No debit is confirmed or pending.";
    }

    private static String quest(Visit v) throws InterruptedException
    {
        Book b = v.b;
        if (b.is("empty"))
        {
            v.add("publish", "Choose a publication and prize");
            return "Use a fresh, unshared Chronicle you created with no stock reward. Deposit a " +
                itemName(b, "rifle") + " and up to " + b.terms.num("limit") + " bank credits.";
        }
        boolean author = b.owns("author", v.player), player = b.owns("recipient", v.player);
        if (b.pending()) return author || player ? WAIT : "This deposit is in use.";
        if (b.is("funding") && author)
        {
            if (b.has("paid.escrow") || b.current() && b.has("holocron"))
                v.add("fundQuest", b.has("paid.escrow") ? "Finish recording funding" : "Review the original deposit");
            v.add("stopQuest", "Cancel and recover the deposit");
            return b.has("paid.escrow") ? "Funding confirmed." : "Funding was interrupted or declined.";
        }
        if (b.is("funded") && !author && b.current() && b.has("holocron"))
        {
            obj_id issue = b.object("holocron");
            if (here(issue) && same(v.player, pgc_quests.getQuestPlayer(issue)))
            {
                if (hasObjVar(issue, pgc_quests.PCG_QUEST_COMPLETE_OBJVAR))
                    return "The Chronicle was completed before registration. Ask its author to review the unassigned prize.";
                if (!hasObjVar(issue, pgc_quests.PCG_QUEST_ACTIVATED_TIME))
                    return "Activate this original Chronicle in your inventory and register it before finishing its tasks.";
                outpost_ledger_publication.activated(b, v.player, issue);
                v.add("acceptQuest", "Bind this active Chronicle to the deposit");
                return "Register the original activated Chronicle here before finishing its tasks.";
            }
        }
        if (b.is("funded") || b.is("accepted"))
        {
            if (author) v.add("stopQuest", "Check completion before cancellation");
            if (player) v.add("resolveQuest", "Check the confirmed completion");
            if (author && b.is("funded")) return "Funding confirmed. Give the original holocron to its recipient. " +
                "They must activate it and register it here before completing it.";
            if (player || author) return "The accepted edition holds the reward. Confirmed completion takes priority.";
        }
        if (b.is("awarded") || b.is("returning"))
        {
            if (author || player) v.add("resolveQuest", "Continue the recorded payout");
            return "The original prize recipient is fixed.";
        }
        if (b.is("claimable") && b.owns("winner", v.player))
        {
            v.add("rifle", "Collect the original rifle");
            return "The reserved rifle is ready." + (b.has("paid.payout") ? " The bank accepted the credit transfer." : "");
        }
        return b.is("claimed") || b.is("cancelled") ? "This deposit is closed." :
            "This register is assigned. Activate the funded original before returning here.";
    }

    private static String passage(Visit v)
    {
        Book b = v.b;
        if (b.is("empty"))
        {
            v.add("travel", "Review each leg and fare");
            return "Reserve one through ticket at departure port #" + b.terms.list("ports")[0] +
                ". Native transit controls boarding and confirms each arrival.";
        }
        if (!b.owns("passenger", v.player)) return "This travel allotment is already assigned.";
        if (b.is("void")) return "The fare was not funded. This reservation is void.";
        if (b.is("cancelled")) return "The bank accepted the unused fare refund of " + b.value("refunded") + " credits.";
        if (b.is("arrived")) return "All booked legs have confirmed arrival.";
        if (!b.pending() && (b.is("charging") || b.is("refunding"))) v.add("refreshTicket", "Continue ticket settlement");
        if (!b.has("withdrawn") && (b.is("ticketed") || b.is("inTransit") || b.is("charging") && b.pending()))
            v.add("stopTravel", "Request cancellation of unused legs");
        return "Last confirmed port #" + b.value("at") + ". Completed " + b.value("completed") + " of " +
            b.value("legs") + " legs. " + b.value("remaining") + " credits unflown. " +
            (b.pending() ? WAIT : b.is("inTransit") ? "Awaiting an actual arrival or refusal." :
            b.is("ticketed") ? "Present this ticket to the enrolled transit service." : "Check settlement.");
    }

    static String menu(Visit v) throws InterruptedException
    {
        switch (v.feature)
        {
            case "M187": return auction(v);
            case "M188": return steel(v);
            case "M190": return outpost_ledger_barter.menu(v);
            case "M198": return remittance(v);
            case "M272": return quest(v);
            case "M468": return passage(v);
            default: throw new IllegalArgumentException("Unknown counter.");
        }
    }

    private static String stocked(Visit v, String template) throws InterruptedException
    {
        tradeable(v.item());
        stock(v.item(), directInventory(v.player, v.item()), v.b.terms.value(template));
        return outpost_ledger_payment.describe(v.item());
    }

    private static int stack(Visit v) throws InterruptedException
    {
        obj_id item = v.item();
        directInventory(v.player, item);
        tradeable(item);
        need(isResourceContainer(item) && v.b.owns("type", getResourceContainerResourceType(item)),
            "Choose the signed steel type.");
        int units = getResourceContainerQuantity(item);
        need(units > 0 && units <= v.b.count("remaining"), "Split the stack and review the new total.");
        return units;
    }

    private static String itinerary(Book b)
    {
        String[] ports = b.terms.list("ports"), fares = b.terms.list("fares");
        StringBuilder path = new StringBuilder();
        int total = 0;
        for (int i = 0; i < fares.length; ++i)
        {
            total += Integer.parseInt(fares[i]);
            path.append(ports[i]).append(" to ").append(ports[i+1]).append(" for ").append(fares[i]).append("\n");
        }
        return "Pay " + total + " bank credits for all " + fares.length +
            " legs? Only unflown legs are refundable after transit clears.\nPort IDs and fares\n" + path;
    }

    static String question(Visit v) throws InterruptedException
    {
        Book b = v.b;
        if ("M190".equals(v.feature)) return outpost_ledger_barter.question(v);
        switch (v.action())
        {
            case "list":
                return "Deposit " + stocked(v, "lot") + " until " + closes(b.terms.num("close")) +
                    " for a minimum of " + b.terms.num("minimum") + " credits? If unsold, collect it here.";
            case "listAgain": return "Complete custody of your original lot #" + b.value("lot") + "?";
            case "bid": return "Reserve " + v.amount() + " bank credits on lot #" + b.value("lot") +
                " until outbid or settled at " + closes(b.count("close")) + "? A winning bid pays the seller.";
            case "settle": return "Settle only the recorded auction holds and proceeds for lot #" + b.value("lot") + "?";
            case "pearl": return "Collect lot #" + b.value("lot") + " in your inventory?";
            case "fund":
            case "retrySteel":
                int units = b.terms.num("units"), price = b.terms.num("price");
                return "Deposit " + cost(units, price) + " bank credits for " + units + " units of steel type #" +
                    b.terms.value("steel") + " at " + price + " each through " + closes(b.terms.num("close")) + "?";
            case "fill":
                int count = stack(v);
                return "Deposit stack #" + code(v.item()) + " of resource #" + b.value("type") + "? " + count +
                    " units at " + b.value("price") + " earn " + cost(count, b.count("price")) +
                    " bank credits. This leaves " + (b.count("remaining") - count) + " units on the order.";
            case "pickup":
                long delivery = delivery(b);
                return "Pick up delivery " + delivery + " of " + b.value("units." + delivery) + " units, stack #" +
                    b.value("stack." + delivery) + "?";
            case "releaseSteel":
                return "Withdraw the interrupted delivery of stack #" + b.value("stack") +
                    "? No stack or credits will move. The order balance stays unchanged.";
            case "processSteel":
                return b.has("stack") ? "Resume delivery of stack #" + b.value("stack") + " for the recorded " +
                    b.value("total") + " credits? The original miner keeps the claim." :
                    "Finish the order review and return any unused funded balance when due?";
            case "stopSteel":
                return b.has("paid.escrow") ? "Cancel " + b.value("remaining") + " unfilled units and request " +
                    cost(b.count("remaining"), b.count("price")) + " bank credits back? Completed deliveries remain available." :
                    "Withdraw this unfunded purchase order?";
            case "send":
            case "retrySend":
                boolean first = "send".equals(v.action());
                obj_id who = first ? v.other() : b.object("recipient");
                if (first)
                    need(v.d.getString("first").equals(getPlayerName(who)) &&
                        same(who, getPlayerIdFromFirstName(v.d.getString("first"))), "Review the recipient again.");
                need(playerExists(who), "The recipient is unavailable.");
                int amount = first ? v.amount() : b.count("amount"), fee = first ? b.terms.num("fee") : b.count("fee");
                return "Send " + amount + " credits to " + name(who) + "? Fee " + fee + ". Total bank debit " +
                    (amount + fee) + ". Order " + order(b) + ". An accepted transfer cannot be recalled.";
            case "route": return "Resume order " + b.value("order") + " for " + b.value("amount") +
                " credits to " + name(b.object("recipient")) + "? A refused deposit returns the original amount and fee.";
            case "publish":
                obj_id issue = v.d.getObjId("issue");
                String publication = outpost_ledger_publication.available(issue, v.player);
                if (!v.d.containsKey("publication")) v.d.put("publication", publication);
                need(publication.equals(v.d.getString("publication")), "Check the original edition.");
                return "Deposit " + stocked(v, "rifle") + " and " + v.amount() + " bank credits for Chronicle #" +
                    code(issue) + "? This edition can use only this desk, even after cancellation. Wait for funding before trading it. " +
                    "The recipient must register here after activation.";
            case "fundQuest":
                return b.has("paid.escrow") ? "Confirm custody of the funded rifle #" + b.value("rifle") + "?" :
                    "Retry the original " + b.value("credits") + " credit bank deposit and rifle #" +
                    b.value("rifle") + " for Chronicle #" + b.value("holocron") + "?";
            case "acceptQuest":
                return "Register your activated Chronicle #" + b.value("holocron") + " by " + name(b.object("author")) +
                    " for rifle #" + b.value("rifle") + " and " + b.value("credits") +
                    " credits? The author can cancel before confirmed completion.";
            case "stopQuest":
                return "Cancel this deposit for rifle #" + b.value("rifle") + " and any banked prize of " +
                    b.value("credits") + " credits? A confirmed completion pays the recipient first.";
            case "resolveQuest":
                return "Check the accepted publication and settle " + b.value("credits") + " credits and rifle #" +
                    b.value("rifle") + " with the recorded winner?";
            case "rifle": return "Collect the reserved rifle #" + b.value("rifle") + "?";
            case "travel": return itinerary(b);
            case "refreshTicket": return "Continue settlement of the original " + b.value("total") + " credit ticket?";
            case "stopTravel":
                return "Cancel all unflown legs? " + b.value("remaining") + " credits remain before pending changes. " +
                    "A confirmed arrival deducts that leg before refunding the remainder.";
            default: throw new IllegalArgumentException("Reopen your receipt.");
        }
    }

    private static String order(Book b)
    {
        return b.has("order") ? b.value("order") : b.entry.value("scope") + "." + code(b.host);
    }

    static String commit(Visit v) throws InterruptedException
    {
        Book b = v.b;
        String id = b.entry.id;
        obj_id host = b.host, p = v.player;
        if ("M190".equals(v.feature)) return outpost_ledger_barter.commit(v);
        Receipt r;
        switch (v.action())
        {
            case "list":
            case "listAgain":
                outpost_ledger_trade.listPearl(id, host, p, b.has("lot") ? b.object("lot") : v.item());
                return "Your pearl is listed. Return after closing to settle or collect it.";
            case "bid": r = outpost_ledger_trade.bid(id, host, p, v.amount(), b.version); break;
            case "settle": r = outpost_ledger_trade.settleAuction(id, host); break;
            case "pearl":
                outpost_ledger_trade.collectPearl(id, host, p);
                return "Your pearl is delivered.";
            case "fund":
            case "retrySteel":
                r = outpost_ledger_trade.fundSteelOrder(id, host, p);
                break;
            case "fill":
                int units = stack(v);
                r = outpost_ledger_trade.fillSteelOrder(id, host, p, v.item(), units, cost(units, b.count("price")), b.version);
                break;
            case "pickup":
                outpost_ledger_trade.collectSteel(id, host, p, delivery(b));
                return "Delivery collected. Check this order for more stacks.";
            case "releaseSteel":
                outpost_ledger_trade.withdrawSteel(id, host, p, b.version);
                return "Delivery withdrawn. Reopen the order to resume trading or close the remaining balance.";
            case "processSteel":
            case "stopSteel":
                r = outpost_ledger_trade.finishSteelOrder(id, host, p, "stopSteel".equals(v.action()), b.version);
                break;
            case "send":
                r = outpost_ledger_trade.remit(id, host, p, v.other(), v.amount(), b.terms.num("fee"), order(b));
                break;
            case "retrySend":
                r = outpost_ledger_trade.remit(id, host, p, b.object("recipient"), b.count("amount"), b.count("fee"), order(b));
                break;
            case "route": r = outpost_ledger_trade.remittanceStatus(id, host); break;
            case "publish":
                r = outpost_ledger_custody.fundPublication(b, p, v.d.getObjId("issue"), v.item(), v.amount());
                break;
            case "fundQuest":
                r = outpost_ledger_custody.fundQuest(id, host, p, b.object("rifle"), b.count("credits"),
                    b.value("publication"), b.number("draft"));
                break;
            case "acceptQuest":
                outpost_ledger_custody.acceptQuest(id, host, p, b.object("holocron"), b.value("publication"), b.number("draft"));
                return "Your original Chronicle is registered. Complete it and return with the finished holocron.";
            case "stopQuest":
            case "resolveQuest":
                r = outpost_ledger_custody.resolveQuest(id, host, p, b.owns("author", p), b.number("draft"));
                break;
            case "rifle":
                outpost_ledger_custody.claimQuestRifle(id, host, p);
                return "Your reserved rifle is delivered.";
            case "travel": r = outpost_ledger_routes.buyPassage(id, host, p); break;
            case "refreshTicket": r = outpost_ledger_routes.refreshPassage(id, host); break;
            case "stopTravel": r = outpost_ledger_routes.cancelPassage(id, host, p, b.version); break;
            default: throw new IllegalArgumentException("Unavailable offer.");
        }
        if (r.waitingForBank) return WAIT;
        if (r.facts.containsKey("declined") && !"void".equals(r.state) && !"cancelled".equals(r.state))
            return "A bank request was declined. Check the same receipt before proceeding.";
        if ("inTransit".equals(r.state)) return "Cancellation requested. Wait for a verified flight outcome.";
        return "The register was updated. Reopen this counter to see the current receipt.";
    }
}
