package script.library;

import script.obj_id;
import script.library.outpost_release.Entry;

/** Admission and physical custody. Native stock restrictions still apply. */
public final class outpost_ledger_custody extends outpost_ledger
{
    private outpost_ledger_custody() {}

    private static void visit(obj_id player, obj_id desk) throws InterruptedException
    {
        peaceful(player);
        withinReach(player, desk);
    }

    // A public recovery desk can serve the lender outside a sold building.
    // The original account still owns the journal and the physical item.
    private static void recoveryDesk(Book b, obj_id player, obj_id desk) throws InterruptedException
    {
        visit(player, desk);
        if (!same(b.host, desk)) requirePeer(b.entry, desk);
    }

    public static Receipt inviteGuest(String id, obj_id card, obj_id holder, obj_id guest)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M035");
        Book b = new Book(rule, card);
        if (!b.is("empty")) return b.receipt();
        directInventory(holder, card);
        matchingTemplate(card, b.terms.value("card"));
        need(playerExists(guest) && !same(holder, guest) && now() < b.terms.num("until"),
            "Choose a different registered guest before the invitation expires.");
        b.put("holder", holder);
        b.put("guest", guest);
        b.put("until", b.terms.num("until"));
        return b.save("issued");
    }

    public static Receipt offerPass(String id, obj_id card, obj_id guest, obj_id next, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M035");
        Book b = new Book(rule, card);
        b.issuance();
        b.expect(revision);
        b.phase("issued");
        actor(guest);
        need(now() < b.number("until") && b.owns("guest", guest) && !b.has("guestUsed") &&
            playerExists(next) && !b.owns("holder", next) && !same(next, guest), "The guest invitation is unavailable.");
        b.put("offer", next);
        return b.save("issued");
    }

    public static Receipt acceptPass(String id, obj_id card, obj_id next, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M035");
        Book b = new Book(rule, card);
        b.issuance();
        b.expect(revision);
        b.phase("issued");
        actor(next);
        need(b.owns("offer", next) && now() < b.number("until") && !b.has("guestUsed"), "Offer expired or used.");
        b.put("guest", next);
        b.drop("offer");
        return b.save("issued");
    }

    /** Only true from this invocation authorizes a single entry at the gate. */
    public static boolean admit(String id, obj_id card, obj_id gate, obj_id visitor, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M035");
        Book b = new Book(rule, card);
        b.issuance();
        if (!b.is("issued") || revision != b.version || now() >= b.number("until")) return false;
        visit(visitor, gate);
        matchingTemplate(gate, b.terms.value("gate"));
        requirePeer(rule, gate);
        directInventory(b.object("holder"), card);
        boolean owner = b.owns("holder", visitor);
        if (!owner && !b.owns("guest", visitor)) return false;
        String key = owner ? "holderUsed" : "guestUsed";
        if (b.has(key)) return false;
        b.put(key, visitor);
        if (!owner) b.drop("offer");
        b.save(b.has("holderUsed") && b.has("guestUsed") ? "spent" : "issued");
        return true;
    }

    public static Receipt donateFossil(String id, obj_id display, obj_id donor, obj_id fossil,
        long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M036");
        Book b = new Book(rule, display);
        if (b.is("complete")) return b.receipt();
        if (b.is("empty"))
        {
            b.expect(revision);
            visit(donor, display);
            tradeable(fossil);
            obj_id bag = directInventory(donor, fossil);
            stock(fossil, bag, b.terms.value("fossil"));
            spaceFor(fossil, display);
            b.put("slot", b.terms.value("slot"));
            b.put("fossil", fossil);
            b.put("donor", donor);
            b.put("bag", bag);
            b.save("reserved");
        }
        need(b.owns("donor", donor) && b.owns("fossil", fossil), "Another donation holds this slot.");
        if (same(b.object("bag"), getContainedBy(fossil)))
        {
            b.issuance();
            visit(donor, display);
            tradeable(fossil);
            directInventory(donor, fossil);
        }
        b.move("donation", fossil, b.object("bag"), display);
        need(same(display, getContainedBy(fossil)), "Check physical custody of the fossil.");
        // Display completion and collection credit are one facility record.
        b.put("credited", donor);
        return b.save("complete");
    }

    public static Receipt withdrawFossilOffer(String id, obj_id display, obj_id donor, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M036");
        Book b = new Book(rule, display);
        b.expect(revision);
        b.phase("reserved");
        need(b.owns("donor", donor) && !b.has("moved.donation"), "The fossil was accepted.");
        directInventory(donor, b.object("fossil"));
        b.rows.clear();
        return b.save("empty");
    }

    private static boolean sameExhibition(Book b)
    {
        if (!b.current() || now() >= b.number("until") || !b.owns("curator", getOwner(b.host))) return false;
        if (!b.has("building")) return true;
        obj_id building = b.object("building"), room = b.object("room");
        return here(building) && here(room) && same(room, getContainedBy(b.host)) &&
            same(building, getContainedBy(room)) && b.owns("landlord", getOwner(building));
    }

    public static Receipt lendExhibit(String id, obj_id locker, obj_id lender, obj_id item) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M040");
        Book b = new Book(rule, locker);
        if (b.is("empty"))
        {
            visit(lender, locker);
            tradeable(item);
            obj_id bag = directInventory(lender, item);
            stock(item, bag, b.terms.value("relic"));
            spaceFor(item, locker);
            obj_id curator = getOwner(locker);
            need(isIdValid(curator), "The exhibition needs a recorded operator.");
            b.put("lender", lender);
            b.put("curator", curator);
            obj_id room = getLocation(locker).cell;
            if (isIdValid(room))
            {
                need(here(room) && same(room, getContainedBy(locker)), "Use the original museum room.");
                obj_id building = getContainedBy(room);
                need(here(building), "Load the museum before accepting a loan.");
                if (player_structure.isPlayerStructure(building))
                {
                    b.put("room", room);
                    b.put("building", building);
                    b.put("landlord", getOwner(building));
                }
            }
            b.put("bag", bag);
            b.put("item", item);
            b.put("until", now() + b.terms.num("duration"));
            b.save("depositing");
        }
        need(b.owns("item", item) && b.owns("lender", lender), "Only the original loan can resume.");
        if (!b.is("depositing")) return b.receipt();
        if (!same(locker, getContainedBy(item)))
        {
            directInventory(lender, item);
            if (!sameExhibition(b))
            {
                b.drop("move", "route");
                return b.save("returned");
            }
            visit(lender, locker);
        }
        b.move("loan", item, b.object("bag"), locker);
        return b.save(sameExhibition(b) ? "exhibited" : "held");
    }

    public static obj_id exhibitItem(String id, obj_id locker) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M040");
        Book b = new Book(rule, locker);
        if (!b.is("exhibited")) return null;
        if (!sameExhibition(b))
        {
            b.save("held");
            return null;
        }
        obj_id item = b.object("item");
        stock(item, locker, b.terms.value("relic"));
        return item;
    }

    public static Receipt recallExhibit(String id, obj_id locker, obj_id lender, obj_id desk) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M040");
        Book b = new Book(rule, locker);
        need(b.owns("lender", lender), "Only the recorded lender may retrieve this object.");
        if (b.is("returned")) return b.receipt();
        b.phase("exhibited", "held");
        actor(lender);
        if (b.is("exhibited")) b.save("held");
        recoveryDesk(b, lender, desk);
        b.move("return", b.object("item"), locker, inventory(lender));
        return b.save("returned");
    }

    public static Receipt lendRobe(String id, obj_id robe, obj_id wardrobe, obj_id guest, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M064");
        Book b = new Book(rule, robe);
        b.expect(revision);
        visit(guest, wardrobe);
        requirePeer(rule, wardrobe);
        need(now() < b.terms.num("until"), "The ceremony has ended.");
        if (b.is("returned")) b.renewRobe();
        b.issuance();
        if (!b.is("lending"))
        {
            b.phase("empty", "returned");
            stock(robe, wardrobe, b.terms.value("robe"));
            tradeable(robe);
            obj_id bag = inventory(guest);
            spaceFor(robe, bag);
            b.put("guest", guest);
            b.put("bag", bag);
            b.put("wardrobe", wardrobe);
            b.put("until", b.terms.num("until"));
            b.put("slot", b.terms.value("slot"));
            b.save("lending");
        }
        need(b.owns("guest", guest) && b.owns("wardrobe", wardrobe), "Another guest has reserved this robe.");
        if (hasScript(robe, "outpost.ledger.journal"))
        {
            need(id.equals(binding(robe, "outpost.ledgerJournal.M064")), "Review the original wardrobe binding.");
            outpost_ledger_journal.robeDue(robe, null);
        }
        b.move("lend", robe, wardrobe, b.object("bag"));
        return b.save("borrowed");
    }

    public static boolean mayWearRobe(String id, obj_id robe, obj_id guest, String slot) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M064");
        Book b = new Book(rule, robe);
        return b.current() && b.is("borrowed") && b.owns("guest", guest) && b.value("slot").equals(slot) &&
            now() < b.number("until") && (b.owns("bag", getContainedBy(robe)) || same(guest, getContainedBy(robe)));
    }

    /** Run on the wardrobe timer and again on login, before equipment effects.
     * When the wardrobe is unloaded, remove the wearable into the borrower's
     * inventory and hold it there under the loan transfer guard. */
    public static Receipt reconcileRobe(String id, obj_id robe, boolean surrender, obj_id guest)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M064");
        Book b = new Book(rule, robe);
        if (b.is("empty") || b.is("returned")) return b.receipt();
        need(b.owns("guest", guest), "Wrong borrower.");
        obj_id wardrobe = b.object("wardrobe");
        if (b.is("lending") && same(wardrobe, getContainedBy(robe)))
        {
            if (!surrender && b.current() && now() < b.number("until")) return b.receipt();
            b.drop("move", "route");
            return b.save("returned");
        }
        if (b.is("lending"))
            b.move("lend", robe, wardrobe, b.object("bag"));
        if (!b.is("returning"))
        {
            if (!surrender && b.current() && now() < b.number("until"))
                return b.is("borrowed") ? b.receipt() : b.save("borrowed");
            if (surrender) actor(guest);
            b.save("returning");
        }
        obj_id bag = b.object("bag");
        if (b.has("directReturn"))
        {
            b.move("return", robe, guest, wardrobe);
            return b.save("returned");
        }
        if (same(getContainedBy(robe), guest))
        {
            need(here(guest) && same(robe, getObjectInSlot(guest, b.value("slot"))), "Check the original equipped robe.");
            if (here(wardrobe) && canPutIn(robe, wardrobe) == CEC_SUCCESS)
            {
                b.put("directReturn", 1);
                b.save("returning");
                b.move("return", robe, guest, wardrobe);
                return b.save("returned");
            }
            need(here(bag) && same(guest, getContainedBy(bag)) &&
                canPutIn(robe, bag) == CEC_SUCCESS && putIn(robe, bag) &&
                same(bag, getContainedBy(robe)) && !same(robe, getObjectInSlot(guest, b.value("slot"))),
                "Hold the expired robe until normal unequip can finish.");
        }
        if (!here(wardrobe)) return b.receipt();
        b.move("return", robe, bag, wardrobe);
        return b.save("returned");
    }

    /** A single immovable lease counter serves this room. Former tenants'
     * individual storage claims remain on it when a new lease starts. */
    public static Receipt rentSuite(String id, obj_id locker, obj_id tenant, obj_id suite, int confirmedRent,
        long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M204");
        Book b = new Book(rule, locker);
        visit(tenant, locker);
        b.issuance();
        b.expect(revision);
        local(suite);
        need(same(suite, b.terms.object("room")) && confirmedRent == cost(b.terms.num("rent"), b.terms.num("terms")),
            "Confirm the same suite, term and rent.");
        if (!b.is("funding"))
        {
            need(b.is("empty") || b.is("leased") && now() >= b.number("end"),
                "The current lease has not ended.");
            need(!b.has("move") && !b.has("deposit") && !b.has("pickup") && getBankBalance(tenant) >= confirmedRent,
                "Finish outstanding storage movements and confirm available rent.");
            b.drop("paid.rent", "begin", "end");
            b.put("tenant", tenant);
            b.put("suite", suite);
            b.put("rent", confirmedRent);
            b.put("period", b.terms.num("period"));
            b.put("terms", b.terms.num("terms"));
            b.save("funding");
        }
        need(b.owns("tenant", tenant), "A different rental is pending.");
        if (!b.pay("rent", tenant, locker, confirmedRent)) return b.receipt();
        return startLease(b);
    }

    private static Receipt startLease(Book b)
    {
        long start = now();
        b.put("begin", start);
        b.put("end", start + cost(b.count("terms"), b.count("period")));
        return b.save("leased");
    }

    public static Receipt leaseStatus(String id, obj_id locker) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M204");
        Book b = new Book(rule, locker);
        if (!b.is("funding") || b.pending()) return b.receipt();
        if (b.has("paid.rent")) return startLease(b);
        // A refused payment or an interruption before submission grants no
        // access. A second debit always requires another in-person approval.
        return b.save("empty");
    }

    public static Receipt migrateSuite(String id, obj_id locker, long revision, String migration) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M204");
        return new Book(rule, locker).migrate(revision, migration);
    }

    private static boolean tenantNow(Book b, obj_id tenant)
    {
        return b.current() && b.is("leased") && b.owns("tenant", tenant) &&
            now() >= b.number("begin") && now() < b.number("end");
    }

    public static boolean mayEnterSuite(String id, obj_id locker, obj_id tenant, obj_id suite)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M204");
        Book b = new Book(rule, locker);
        actor(tenant);
        return tenantNow(b, tenant) && b.owns("suite", suite) && here(suite);
    }

    public static Receipt depositBelonging(String id, obj_id locker, obj_id tenant, obj_id item, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M204");
        Book b = new Book(rule, locker);
        String key = "stored." + code(item);
        if (!b.has("deposit"))
        {
            b.expect(revision);
            visit(tenant, locker);
            need(tenantNow(b, tenant) && !b.has(key) && !b.has("pickup") && b.rows.size() < 100,
                "Items can only be registered by the active tenant while storage is available.");
            obj_id bag = directInventory(tenant, item);
            tradeable(item);
            spaceFor(item, locker);
            b.put("bag", bag);
            b.put("deposit", item);
            b.save("leased");
        }
        need(b.owns("tenant", tenant) && b.owns("deposit", item), "Resume the original storage request.");
        if (!same(locker, getContainedBy(item)))
        {
            directInventory(tenant, item);
            if (!tenantNow(b, tenant))
            {
                b.drop("move", "route", "deposit", "bag");
                return b.save("leased");
            }
        }
        b.move("store", item, b.object("bag"), locker);
        b.put(key, tenant);
        b.drop("deposit", "bag", "moved.store");
        return b.save("leased");
    }

    public static Receipt retrieveBelonging(String id, obj_id locker, obj_id desk, obj_id tenant, obj_id item)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M204");
        Book b = new Book(rule, locker);
        String key = "stored." + code(item);
        need(b.owns(key, tenant) && !b.has("deposit") && (!b.has("pickup") || b.owns("pickup", item)),
            "No matching personal storage receipt is available.");
        recoveryDesk(b, tenant, desk);
        obj_id bag = inventory(tenant);
        if (!b.has("pickup"))
        {
            spaceFor(item, bag);
            b.put("pickup", item);
            b.save(b.state);
        }
        b.move("pickup", item, locker, bag);
        b.drop(key, "pickup", "moved.pickup");
        return b.save(b.state);
    }

    public static Receipt fundQuest(String id, obj_id vault, obj_id author, obj_id rifle,
        int credits, String publication, long draft) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M272");
        Book b = new Book(rule, vault);
        return fund(b, author, rifle, credits, publication, draft);
    }

    // A non-recipe publication has its own native object ID. The template
    // version is shared by all holocrons and cannot identify one edition.
    static Receipt fundPublication(Book b, obj_id author, obj_id holocron, obj_id rifle, int credits)
        throws InterruptedException
    {
        b.phase("empty");
        String publication = outpost_ledger_publication.available(holocron, author);
        need(!same(holocron, rifle), "Reserve a separate prize.");
        b.put("holocron", holocron);
        return fund(b, author, rifle, credits, publication, holocron.getValue());
    }

    private static Receipt fund(Book b, obj_id author, obj_id rifle, int credits, String publication, long draft)
        throws InterruptedException
    {
        obj_id vault = b.host;
        if (b.is("empty"))
        {
            visit(author, vault);
            need(draft > 0 && credits > 0 && credits <= b.terms.num("limit") && getBankBalance(author) >= credits,
                "Confirm the funded amount and publication revision.");
            obj_id bag = directInventory(author, rifle);
            tradeable(rifle);
            stock(rifle, bag, b.terms.value("rifle"));
            spaceFor(rifle, vault);
            b.put("author", author);
            b.put("rifle", rifle);
            b.put("bag", bag);
            b.put("credits", credits);
            b.put("publication", label(publication));
            b.put("draft", draft);
            b.save("funding");
        }
        need(b.owns("author", author) && b.owns("rifle", rifle) && b.count("credits") == credits &&
            b.value("publication").equals(publication) && b.number("draft") == draft, "Resume the original quest deposit.");
        if (!b.is("funding") || b.pending()) return b.receipt();
        if (!b.has("paid.escrow"))
        {
            b.issuance();
            visit(author, vault);
            if (b.has("holocron")) outpost_ledger_publication.reserve(b, author);
            if (!same(vault, getContainedBy(rifle))) directInventory(author, rifle);
            tradeable(rifle);
        }
        b.move("deposit", rifle, b.object("bag"), vault);
        need(same(vault, getContainedBy(rifle)), "Restore the reserved rifle.");
        if (!b.pay("escrow", author, vault, credits)) return b.receipt();
        return b.save("funded");
    }

    /** The trusted Chronicler publication handler supplies the actual quest
     * created for this recipient. Later drafts cannot redirect its prize. */
    public static Receipt acceptQuest(String id, obj_id vault, obj_id recipient, obj_id quest,
        String publication, long draft) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M272");
        Book b = new Book(rule, vault);
        b.issuance();
        b.phase("funded");
        actor(recipient);
        local(quest);
        if (b.has("holocron")) outpost_ledger_publication.activated(b, recipient, quest);
        String[] tasks = getPlayerQuestTasks(quest);
        need(!b.owns("author", recipient) && b.value("publication").equals(publication) &&
            b.number("draft") == draft && (b.has("holocron") || same(recipient, getTopMostContainer(quest))) && !isPlayerQuestRecipe(quest) &&
            tasks != null && tasks.length > 0 && !isPlayerQuestComplete(quest),
            "Use the exact funded revision and a new accepted player quest.");
        b.put("quest", quest);
        b.put("recipient", recipient);
        return b.save("accepted");
    }

    /** A completed original quest takes priority even if its event arrives
     * after the cancellation request. An unloaded quest is never a loss. */
    public static Receipt resolveQuest(String id, obj_id vault, obj_id actor, boolean cancel, long draft)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M272");
        Book b = new Book(rule, vault);
        need(b.number("draft") == draft && b.owns(cancel ? "author" : "recipient", actor),
            "This request belongs to a different quest revision.");
        if (b.is("claimed") || b.is("cancelled") || b.pending()) return b.receipt();
        if (!b.has("winner"))
        {
            b.phase("funding", "funded", "accepted");
            boolean won = false;
            if (b.is("accepted"))
            {
                obj_id quest = b.object("quest");
                local(quest);
                if (b.has("holocron")) won = outpost_ledger_publication.completed(b);
                else
                {
                    need(b.owns("recipient", getTopMostContainer(quest)), "Check the original recipient and quest.");
                    won = isPlayerQuestComplete(quest);
                }
            }
            need(won || cancel, "The original quest is still active.");
            if (!won)
            {
                visit(actor, vault);
                if (b.is("funding") && b.owns("bag", getContainedBy(b.object("rifle"))))
                {
                    need(!b.has("paid.escrow"), "Locate the funded rifle before cancelling.");
                    b.drop("move", "route");
                    return b.save("cancelled");
                }
            }
            need(same(vault, getContainedBy(b.object("rifle"))), "Confirm custody of the deposited rifle.");
            b.drop("move", "route");
            b.put("winner", b.object(won ? "recipient" : "author"));
            b.save(won ? "awarded" : "returning");
        }
        if (b.is("claimable")) return b.receipt();
        if (b.has("paid.escrow") && !b.pay("payout", vault, b.object("winner"), b.count("credits"))) return b.receipt();
        return b.save("claimable");
    }

    public static Receipt claimQuestRifle(String id, obj_id vault, obj_id claimant) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M272");
        Book b = new Book(rule, vault);
        need(b.owns("winner", claimant), "The reserved reward has a different recipient.");
        if (b.is("claimed")) return b.receipt();
        b.phase("claimable");
        visit(claimant, vault);
        b.move("rifle", b.object("rifle"), vault, inventory(claimant));
        return b.save("claimed");
    }

    private static void crawler(Book b, obj_id device, obj_id vehicleId) throws InterruptedException
    {
        local(device);
        String template = b.has("crawler") ? b.value("crawler") : b.terms.value("crawler");
        need(here(vehicleId) && same(vehicleId, callable.getCDCallable(device)) &&
            same(device, callable.getCallableCD(vehicleId)) &&
            template.equals(vehicle.getVehicleTemplate(device)) &&
            template.equals(getTemplateName(vehicleId)), "Recall the original crawler with its control device.");
    }

    private static void cargoStack(Book b, obj_id stack)
    {
        local(stack);
        need(isResourceContainer(stack) && b.owns("type", getResourceContainerResourceType(stack)) &&
            b.count("units") == getResourceContainerQuantity(stack), "Check the original cargo before releasing it.");
    }

    private static void freight(Book b)
    {
        obj_id stack = b.object("cargo");
        cargoStack(b, stack);
        need(same(b.host, getContainedBy(stack)), "The sealed hold no longer contains the original cargo.");
    }

    /** The sealed hold persists with the control device, not the temporary
     * spawned vehicle. Every recall verifies both control links again. */
    public static Receipt loadFreight(String id, obj_id hold, obj_id device, obj_id vehicleId,
        obj_id pilot, obj_id owner, obj_id stack, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M404");
        Book b = new Book(rule, hold);
        b.issuance();
        need(same(device, b.terms.object("device")), "Use this hold's approved control device.");
        crawler(b, device, vehicleId);
        visit(owner, vehicleId);
        visit(pilot, vehicleId);
        need(same(pilot, getTopMostContainer(device)), "The operator must hold the crawler control device.");
        if (!b.is("loading"))
        {
            b.phase("empty", "unloaded");
            b.expect(revision);
            obj_id bag = directInventory(owner, stack);
            tradeable(stack);
            int units = getResourceContainerQuantity(stack);
            need(units > 0 && same(getResourceContainerResourceType(stack), b.terms.object("resource")),
                "Choose an eligible ore stack.");
            spaceFor(stack, hold);
            b.clearFreight();
            b.put("owner", owner);
            b.put("device", device);
            b.put("crawler", b.terms.value("crawler"));
            b.put("factory", b.terms.value("factory"));
            b.put("cargo", stack);
            b.put("type", b.terms.object("resource"));
            b.put("units", units);
            b.put("bag", bag);
            b.save("loading");
        }
        need(b.owns("device", device) && b.owns("owner", owner) && b.owns("cargo", stack), "Resume the original deposit.");
        cargoStack(b, stack);
        if (!same(hold, getContainedBy(stack)))
        {
            tradeable(stack);
            directInventory(owner, stack);
        }
        b.move("load", stack, b.object("bag"), hold);
        freight(b);
        return b.save("loaded");
    }

    public static Receipt migrateFreight(String id, obj_id hold, long revision, String migration) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M404");
        return new Book(rule, hold).migrate(revision, migration);
    }

    public static Receipt approveCargoTransfer(String id, obj_id hold, obj_id owner, obj_id buyer, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M404");
        Book b = new Book(rule, hold);
        b.issuance();
        b.phase("loaded");
        b.expect(revision);
        actor(owner);
        freight(b);
        need(b.owns("owner", owner) && playerExists(buyer) && !same(owner, buyer), "The cargo owner must name this buyer.");
        b.put("buyer", buyer);
        return b.save("loaded");
    }

    public static boolean maySellCrawler(String id, obj_id hold, obj_id device, obj_id buyer, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M404");
        Book b = new Book(rule, hold);
        if (!same(device, b.terms.object("device"))) return false;
        if (b.is("empty") || b.is("unloaded")) return true;
        if (!b.current() || !b.is("loaded") || b.version != revision || !b.owns("device", device) || !b.owns("buyer", buyer))
            return false;
        freight(b);
        obj_id seller = getTopMostContainer(device);
        actor(seller);
        need(!same(seller, buyer), "Check the original device holder before sale.");
        b.put("seller", seller);
        b.put("sale", revision);
        b.save("selling");
        return true;
    }

    /** Native refusal must be confirmed by the seller still holding the device. */
    public static Receipt cancelCrawlerSale(String id, obj_id hold, obj_id device, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M404");
        Book b = new Book(rule, hold);
        b.phase("selling");
        local(device);
        need(b.owns("device", device) && b.number("sale") == revision &&
            b.owns("seller", getTopMostContainer(device)) && !isInSecureTrade(device),
            "Confirm native cancellation and original control-device custody first.");
        b.drop("buyer", "seller", "sale");
        return b.save("loaded");
    }

    public static Receipt confirmCrawlerSale(String id, obj_id hold, obj_id device, obj_id buyer, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M404");
        Book b = new Book(rule, hold);
        b.phase("selling");
        need(b.number("sale") == revision, "Recover the exact pending sale.");
        freight(b);
        local(device);
        need(b.owns("buyer", buyer) && b.owns("device", device) && same(buyer, getTopMostContainer(device)),
            "Wait for native transfer of the original control device to the approved buyer.");
        b.put("owner", buyer);
        b.drop("buyer", "seller", "sale");
        return b.save("loaded");
    }

    public static Receipt unloadFreight(String id, obj_id hold, obj_id device, obj_id vehicleId,
        obj_id owner, obj_id factory) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M404");
        Book b = new Book(rule, hold);
        if (b.is("unloaded")) return b.receipt();
        b.phase("loaded", "unloading");
        need(b.owns("owner", owner) && b.owns("device", device), "Only the recorded cargo owner can unload.");
        crawler(b, device, vehicleId);
        visit(owner, vehicleId);
        visit(owner, factory);
        matchingTemplate(factory, b.value("factory"));
        requirePeer(rule, factory);
        if (b.is("loaded"))
        {
            freight(b);
            spaceFor(b.object("cargo"), inventory(owner));
            b.drop("buyer");
            b.save("unloading");
        }
        if (!b.has("moved.unload") && same(hold, getContainedBy(b.object("cargo")))) freight(b);
        b.move("unload", b.object("cargo"), hold, inventory(owner));
        return b.save("unloaded");
    }
}
