package script.library;

import script.obj_id;
import script.library.outpost_release.Entry;

/** Dedicated, non-lootable, bank-enabled vaults. One register per contract. */
public final class outpost_ledger_trade extends outpost_ledger
{
    private outpost_ledger_trade() {}

    private static void customer(Book b, obj_id player) throws InterruptedException
    {
        peaceful(player);
        withinReach(player, b.host);
        need(!same(player, b.host), "Use the registered vault.");
    }

    private static void funds(obj_id player, int amount)
    {
        need(amount > 0 && getBankBalance(player) >= amount, "Check the quoted total and bank balance.");
    }

    private static void collect(Book b, String tag, obj_id player, obj_id item) throws InterruptedException
    {
        customer(b, player);
        b.move(tag, item, b.host, inventory(player));
    }

    public static Receipt listPearl(String id, obj_id vault, obj_id seller, obj_id pearl) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M187");
        Book b = new Book(rule, vault);
        customer(b, seller);
        if (b.is("empty"))
        {
            b.issuance();
            need(now() < b.terms.num("close"), "This sale has closed.");
            tradeable(pearl);
            obj_id bag = directInventory(seller, pearl);
            stock(pearl, bag, b.terms.value("lot"));
            spaceFor(pearl, vault);
            b.put("seller", seller);
            b.put("lot", pearl);
            b.put("bag", bag);
            b.put("close", b.terms.num("close"));
            b.put("minimum", b.terms.num("minimum"));
            b.put("sequence", 0);
            b.save("depositing");
        }
        need(b.owns("seller", seller) && b.owns("lot", pearl), "A different sale already owns this register.");
        if (!b.is("depositing")) return b.receipt();
        tradeable(pearl);
        b.move("lot", pearl, b.object("bag"), vault);
        return b.save("open");
    }

    /** The compare token orders offers even within the same clock second. */
    public static Receipt bid(String id, obj_id vault, obj_id bidder, int amount, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M187");
        Book b = new Book(rule, vault);
        b.issuance();
        b.phase("open");
        b.expect(revision);
        customer(b, bidder);
        long accepted = now();
        need(accepted < b.number("close") && !b.owns("seller", bidder) && !b.owns("leader", bidder) &&
            amount >= b.count("minimum") && (!b.has("price") || amount > b.count("price")),
            "The sale closed or a prior bid has precedence.");
        stock(b.object("lot"), vault, b.terms.value("lot"));
        funds(bidder, amount);
        b.put("bidder", bidder);
        b.put("offer", amount);
        b.put("accepted", accepted);
        b.put("sequence", b.number("sequence") + 1);
        b.save("reserving");
        b.pay("bid", bidder, vault, amount);
        return b.receipt();
    }

    public static Receipt settleAuction(String id, obj_id vault) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M187");
        Book b = new Book(rule, vault);
        if (b.pending()) return b.receipt();
        if (b.is("reserving"))
        {
            // No request went out if the first write completed alone. A
            // declined offer never displaces a previously funded leader.
            if (!b.has("paid.bid"))
            {
                b.drop("offer", "bidder", "accepted");
                return b.save("open");
            }
            if (b.has("leader"))
            {
                b.put("loser", b.object("leader"));
                b.put("release", b.count("price"));
            }
            b.put("leader", b.object("bidder"));
            b.put("price", b.count("offer"));
            b.put("placed", b.number("accepted"));
            b.drop("paid.bid", "offer", "bidder", "accepted");
            b.save(b.has("loser") ? "releasing" : "open");
        }
        if (b.is("releasing"))
        {
            if (!b.pay("release", vault, b.object("loser"), b.count("release"))) return b.receipt();
            b.drop("loser", "release", "paid.release");
            b.save("open");
        }
        if (!b.is("open") || now() < b.number("close")) return b.receipt();
        obj_id lot = b.object("lot");
        tradeable(lot);
        need(same(vault, getContainedBy(lot)), "The pearl has left its protected vault.");
        if (b.has("leader") && !b.pay("sale", vault, b.object("seller"), b.count("price"))) return b.receipt();
        b.put("recipient", b.object(b.has("leader") ? "leader" : "seller"));
        return b.save("collect");
    }

    public static Receipt collectPearl(String id, obj_id vault, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M187");
        Book b = new Book(rule, vault);
        need(b.owns("recipient", player), "This is another character's lot.");
        if (b.is("closed")) return b.receipt();
        b.phase("collect");
        collect(b, "pearl", player, b.object("lot"));
        return b.save("closed");
    }

    public static Receipt fundSteelOrder(String id, obj_id vault, obj_id buyer) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M188");
        Book b = new Book(rule, vault);
        if (b.is("empty"))
        {
            customer(b, buyer);
            int units = b.terms.num("units"), price = b.terms.num("price");
            need(now() < b.terms.num("close"), "Order period has ended.");
            funds(buyer, cost(units, price));
            b.put("buyer", buyer);
            b.put("units", units);
            b.put("remaining", units);
            b.put("price", price);
            b.put("type", b.terms.object("steel"));
            b.put("close", b.terms.num("close"));
            b.put("sequence", 0);
            b.put("stored", 0);
            b.save("funding");
        }
        need(b.owns("buyer", buyer), "The order has a different buyer.");
        if (!b.is("funding")) return b.receipt();
        if (!b.has("paid.escrow"))
        {
            if (b.pending()) return b.receipt();
            b.issuance();
            customer(b, buyer);
            need(now() < b.number("close"), "Order period has ended.");
        }
        if (!b.pay("escrow", buyer, vault, cost(b.count("units"), b.count("price")))) return b.receipt();
        return b.save("open");
    }

    /** An oversized or stale offer receives the current quantity and unit
     * price without moving any steel. Split with the native inventory first. */
    public static Receipt fillSteelOrder(String id, obj_id vault, obj_id miner, obj_id stack,
        int approvedUnits, int approvedTotal, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M188");
        Book b = new Book(rule, vault);
        if (!b.is("open") || revision != b.version || approvedUnits > b.count("remaining"))
            return b.receipt();
        b.issuance();
        customer(b, miner);
        need(now() < b.number("close") && !b.owns("buyer", miner) && b.count("stored") < 24 &&
            !b.has("move") && !b.has("moved.pickup"),
            "The order has closed or the buyer must collect existing deliveries.");
        tradeable(stack);
        obj_id bag = directInventory(miner, stack);
        need(b.owns("type", getResourceContainerResourceType(stack)) && approvedUnits == getResourceContainerQuantity(stack) &&
            cost(approvedUnits, b.count("price")) == approvedTotal, "Confirm the exact eligible steel stack and payout.");
        spaceFor(stack, vault);
        b.put("miner", miner);
        b.put("stack", stack);
        b.put("bag", bag);
        b.put("fill", approvedUnits);
        b.put("total", approvedTotal);
        b.save("receiving");
        return settleSteel(b, miner);
    }

    // The transfer can stop after the intent is saved, including before
    // putIn runs. Only the vault can attest that it never took this stack.
    // A missing record, unresolved child or conflicting receipt needs review.
    static boolean unreceivedSteel(Book b)
    {
        if (!b.is("receiving") || b.pending() || b.has("bank.route") ||
            b.has("paid.miner") || b.has("moved.delivery")) return false;
        obj_id stack = b.object("stack");
        if (b.has("move") || b.has("route"))
        {
            String route = code(stack) + ":" + code(b.object("bag")) + ":" + code(b.host);
            if (!b.has("move") || !"delivery".equals(b.value("move")) ||
                !b.has("route") || !route.equals(b.value("route"))) return false;
        }
        local(b.host);
        if (here(stack) && same(b.host, getContainedBy(stack))) return false;
        obj_id[] contents = getContents(b.host);
        if (contents == null) return false;
        for (obj_id item : contents)
            if (!isIdValid(item) || same(stack, item)) return false;
        return true;
    }

    static void withdrawSteel(String id, obj_id vault, obj_id participant, long revision) throws InterruptedException
    {
        Book b = new Book(outpost_extension.require(id, "M188"), vault);
        b.expect(revision);
        customer(b, participant);
        need((b.owns("miner", participant) || b.owns("buyer", participant)) && unreceivedSteel(b),
            "The vault can no longer release this delivery. Check its current receipt.");
        b.drop("move", "route", "miner", "stack", "fill", "bag", "total");
        b.save("open");
    }

    private static Receipt settleSteel(Book b, obj_id participant) throws InterruptedException
    {
        obj_id stack = b.object("stack");
        local(stack);
        need(b.owns("type", getResourceContainerResourceType(stack)) && getResourceContainerQuantity(stack) == b.count("fill"),
            "Restore the original steel stack before settling this delivery.");
        if (b.is("receiving"))
        {
            if (!same(b.host, getContainedBy(stack)))
            {
                need(b.owns("miner", participant) && now() < b.number("close"),
                    "Only the original miner may resume delivery before closing.");
                customer(b, participant);
                tradeable(stack);
                need(b.owns("bag", directInventory(participant, stack)), "Return the stack to its original bag.");
            }
            b.move("delivery", stack, b.object("bag"), b.host);
            b.save("paying");
        }
        need(same(b.host, getContainedBy(stack)), "The steel is no longer secured.");
        if (!b.pay("miner", b.host, b.object("miner"), b.count("total"))) return b.receipt();
        int left = b.count("remaining") - b.count("fill");
        long number = b.number("sequence") + 1;
        b.put("sequence", number);
        b.put("stack." + number, stack);
        b.put("units." + number, b.count("fill"));
        b.put("remaining", left);
        b.put("stored", b.count("stored") + 1);
        b.drop("stack", "miner", "fill", "bag", "total", "paid.miner", "moved.delivery");
        return b.save(left == 0 ? "closed" : "open");
    }

    public static Receipt finishSteelOrder(String id, obj_id vault, obj_id buyer, boolean cancel, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M188");
        Book b = new Book(rule, vault);
        if (b.is("receiving") || b.is("paying"))
        {
            b.expect(revision);
            return settleSteel(b, buyer);
        }
        if (b.is("closed") || b.pending()) return b.receipt();
        if (b.is("funding"))
        {
            if (b.has("paid.escrow")) b.save("open");
            else
            {
                if (now() < b.number("close"))
                {
                    if (!cancel) return b.receipt();
                    b.expect(revision);
                    need(b.owns("buyer", buyer), "Only the buyer may withdraw this unfunded order.");
                    customer(b, buyer);
                }
                return b.save("closed");
            }
        }
        if (b.is("open"))
        {
            if (now() < b.number("close"))
            {
                if (!cancel) return b.receipt();
                b.expect(revision);
                need(b.owns("buyer", buyer), "Only the buyer may cancel this order.");
                customer(b, buyer);
            }
            need(!b.has("move") && !b.has("moved.pickup"), "Finish the current pickup first.");
            b.save("closing");
        }
        b.phase("closing");
        int refund = cost(b.count("remaining"), b.count("price"));
        if (!b.pay("refund", vault, b.object("buyer"), refund)) return b.receipt();
        b.put("refund", refund);
        return b.save("closed");
    }

    public static Receipt collectSteel(String id, obj_id vault, obj_id buyer, long delivery) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M188");
        Book b = new Book(rule, vault);
        need(b.owns("buyer", buyer) && delivery > 0 && delivery <= b.number("sequence"), "Invalid delivery receipt.");
        String key = "stack." + delivery;
        if (!b.has(key)) return b.receipt();
        b.phase("open", "closed");
        obj_id stack = b.object(key);
        // A confirmed pickup can be consumed or split before the follow-up
        // write. Book.move still checks the exact delivery and destination.
        if (!b.has("moved.pickup"))
            need(b.owns("type", getResourceContainerResourceType(stack)) &&
                getResourceContainerQuantity(stack) == b.count("units." + delivery), "Check the reserved stack.");
        collect(b, "pickup", buyer, stack);
        b.drop(key, "units." + delivery, "moved.pickup");
        b.put("stored", b.count("stored") - 1);
        return b.save(b.state);
    }

    private static void offerReady(Book b, obj_id left, obj_id right, obj_id offered, obj_id requested, int price)
        throws InterruptedException
    {
        customer(b, left);
        customer(b, right);
        need(!same(left, right) && !same(offered, requested) && price <= b.terms.num("limit"),
            "Choose two traders, distinct items and the approved amount.");
        tradeable(offered);
        tradeable(requested);
        stock(offered, directInventory(left, offered), b.terms.value("offer"));
        stock(requested, directInventory(right, requested), b.terms.value("exchange"));
        funds(left, price);
    }

    // The native resource quantity is separate from TangibleObject's count.
    // A split can leave the original object ID and ordinary count unchanged.
    private static void recordBundle(Book b, String key, obj_id item)
    {
        b.drop(key + "Resource");
        if (isResourceContainer(item))
        {
            int units = getResourceContainerQuantity(item);
            need(units > 0, "Choose a nonempty resource stack.");
            b.put(key + "Resource", getResourceContainerResourceType(item));
            b.put(key + "Count", units);
        }
        else b.put(key + "Count", getCount(item));
    }

    private static boolean sameBundle(Book b, String key, obj_id item)
    {
        return isResourceContainer(item)
            ? b.owns(key + "Resource", getResourceContainerResourceType(item)) &&
                getResourceContainerQuantity(item) == b.count(key + "Count")
            : !b.has(key + "Resource") && getCount(item) == b.count(key + "Count");
    }

    /** Both parties must accept this exact offer number, including after any edit. */
    public static Receipt offerBarter(String id, obj_id vault, obj_id editor, obj_id left, obj_id right,
        obj_id offered, obj_id requested, int credits, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M190");
        Book b = new Book(rule, vault);
        b.issuance();
        b.expect(revision);
        b.phase("empty", "offered");
        need((same(editor, left) || same(editor, right)) &&
            (b.is("empty") || b.owns("left", left) && b.owns("right", right)), "Keep both original traders.");
        offerReady(b, left, right, offered, requested, credits);
        b.put("left", left);
        b.put("right", right);
        b.put("offered", offered);
        b.put("requested", requested);
        recordBundle(b, "offer", offered);
        recordBundle(b, "request", requested);
        b.put("credits", credits);
        b.put("offer", b.version + 1);
        b.drop("acceptedLeft", "acceptedRight");
        return b.save("offered");
    }

    public static Receipt acceptBarter(String id, obj_id vault, obj_id trader, long offer) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M190");
        Book b = new Book(rule, vault);
        need((b.owns("left", trader) || b.owns("right", trader)) && offer == b.number("offer"),
            "Review both bundles at their current revision.");
        if (!b.is("offered")) return b.receipt();
        b.issuance();
        obj_id left = b.object("left"), right = b.object("right");
        obj_id x = b.object("offered"), y = b.object("requested");
        offerReady(b, left, right, x, y, b.count("credits"));
        need(sameBundle(b, "offer", x) && sameBundle(b, "request", y),
            "A quantity changed. Submit a new offer.");
        String accepted = same(trader, left) ? "acceptedLeft" : "acceptedRight";
        if (b.has(accepted)) return b.receipt();
        b.put(accepted, offer);
        if (!b.has("acceptedLeft") || !b.has("acceptedRight")) return b.save("offered");
        spaceFor(x, vault);
        spaceFor(y, vault);
        need((long)getVolume(x) + getVolume(y) <= getVolumeFree(vault), "The exchange vault lacks space.");
        b.put("bagLeft", inventory(left));
        b.put("bagRight", inventory(right));
        b.save("accepted");
        return exchange(b);
    }

    private static Receipt exchange(Book b) throws InterruptedException
    {
        obj_id x = b.object("offered"), y = b.object("requested");
        tradeable(x);
        tradeable(y);
        need(sameBundle(b, "offer", x) && sameBundle(b, "request", y),
            "A bundle changed. Hold the exchange for recovery.");
        b.move("first", x, b.object("bagLeft"), b.host);
        b.move("second", y, b.object("bagRight"), b.host);
        need(same(b.host, getContainedBy(x)) && same(b.host, getContainedBy(y)), "Secure both original items first.");
        if (!b.pay("credits", b.object("left"), b.object("right"), b.count("credits"))) return b.receipt();
        // One receipt changes both claims. Delivery to a full or offline
        // inventory can wait without reopening the exchange.
        return b.save("exchanged");
    }

    public static Receipt settleBarter(String id, obj_id vault, obj_id trader, long offer, boolean cancel)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M190");
        Book b = new Book(rule, vault);
        need((b.owns("left", trader) || b.owns("right", trader)) && offer == b.number("offer"),
            "Use the accepted barter identity.");
        if (b.pending() || b.is("returned") || b.is("exchanged")) return b.receipt();
        if (b.has("paid.credits")) return exchange(b);
        if (!cancel) return b.is("accepted") ? exchange(b) : b.receipt();
        customer(b, trader);
        if (b.is("offered")) return b.save("cancelled");
        if (b.is("cancelled")) return b.receipt();
        b.phase("accepted");
        // A synchronous move might have finished just before interruption.
        // Never request a new transfer merely to cancel an exchange.
        for (String side : new String[]{"left","right"})
        {
            boolean first = side.equals("left");
            obj_id item = b.object(first ? "offered" : "requested");
            local(item);
            if (!same(b.host, getContainedBy(item)))
            {
                need(b.owns(first ? "bagLeft" : "bagRight", getContainedBy(item)), "Resolve a missing barter item.");
                b.put("claimed." + side, 1);
            }
        }
        b.drop("move", "route");
        return b.save("returned");
    }

    public static Receipt claimBarter(String id, obj_id vault, obj_id trader) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M190");
        Book b = new Book(rule, vault);
        b.phase("exchanged", "returned");
        boolean left = b.owns("left", trader);
        need(left || b.owns("right", trader), "This exchange belongs to different traders.");
        String side = left ? "left" : "right";
        if (b.has("claimed." + side)) return b.receipt();
        obj_id item = b.object(left == b.is("returned") ? "offered" : "requested");
        if (!b.has("moved.claim." + side))
        {
            tradeable(item);
            if (b.is("exchanged"))
                need(sameBundle(b, left ? "request" : "offer", item), "Restore the original accepted bundle.");
        }
        collect(b, "claim." + side, trader, item);
        b.put("claimed." + side, 1);
        return b.save(b.state);
    }

    /** An immutable, dedicated remittance account holds the fee. The first
     * transfer is the complete quoted debit. The second goes to the recorded
     * network ID, never a later name resolution. */
    public static Receipt remit(String id, obj_id vault, obj_id sender, obj_id recipient, int amount,
        int confirmedFee, String order) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M198");
        Book b = new Book(rule, vault);
        if (b.is("empty"))
        {
            customer(b, sender);
            need(playerExists(recipient) && !same(sender, recipient) && !same(vault, recipient) &&
                amount > 0 && amount <= b.terms.num("limit") && confirmedFee == b.terms.num("fee"),
                "Confirm the registered recipient, amount and current fee.");
            funds(sender, amount + confirmedFee);
            b.put("order", label(order));
            b.put("sender", sender);
            b.put("recipient", recipient);
            b.put("amount", amount);
            b.put("fee", confirmedFee);
            b.save("quoted");
        }
        need(b.owns("sender", sender) && b.owns("recipient", recipient) && amount == b.count("amount") &&
            confirmedFee == b.count("fee") && b.value("order").equals(order), "Resume the original remittance.");
        if (b.is("quoted") && !b.has("paid.debit") && !b.pending())
        {
            b.issuance();
            customer(b, sender);
            need(playerExists(recipient), "This character can no longer receive payments.");
            b.pay("debit", sender, vault, amount + confirmedFee);
        }
        return settleRemittance(b);
    }

    private static Receipt settleRemittance(Book b) throws InterruptedException
    {
        if (b.pending() || b.is("sent") || b.is("refunded") || !b.has("paid.debit")) return b.receipt();
        if (b.is("refunding"))
        {
            if (!b.pay("refund", b.host, b.object("sender"), b.count("amount") + b.count("fee"))) return b.receipt();
            return b.save("refunded");
        }
        if (!b.has("paid.deposit"))
        {
            if (!playerExists(b.object("recipient")) || "deposit".equals(b.rows.get("declined")))
            {
                b.save("refunding");
                return settleRemittance(b);
            }
            b.pay("deposit", b.host, b.object("recipient"), b.count("amount"));
            return b.receipt();
        }
        return b.save("sent");
    }

    public static Receipt remittanceStatus(String id, obj_id vault) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M198");
        return settleRemittance(new Book(rule, vault));
    }
}
