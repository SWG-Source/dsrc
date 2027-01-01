package script.library;

import java.util.HashSet;
import java.util.Set;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Run on the wearer or donor. Keep stock equipment edits gated while recovering an exchange. */
public final class outpost_ledger_fit extends outpost_ledger
{
    private static void wearable(obj_id player, obj_id piece)
    {
        local(piece);
        obj_id link = getBioLink(piece);
        need(!isInSecureTrade(piece) && (!isIdValid(link) || same(link, player)) &&
            canEquipWearable(player, piece), "Check each garment's ownership, certification and wear restrictions.");
    }

    private static void removeToBag(obj_id player, obj_id item, obj_id bag)
    {
        need(same(player, getContainedBy(item)) && !isInSecureTrade(item), "The reserved clothing changed hands.");
        spaceFor(item, bag);
        need(putIn(item, bag) && same(bag, getContainedBy(item)), "Make room for the exact displaced garment.");
    }

    private static void wearFromBag(obj_id player, obj_id bag, obj_id item, String slot)
    {
        wearable(player, item);
        need(same(bag, getContainedBy(item)) && !isIdValid(getObjectInSlot(player, slot)) &&
            canPutInSlot(item, player, slot) == CEC_SUCCESS && equip(item, player, slot) &&
            same(item, getObjectInSlot(player, slot)), "The game did not confirm the reserved slot.");
    }

    private static Receipt restore(Book b) throws InterruptedException
    {
        obj_id player = b.host, bag = inventory(player);
        need(b.owns("bag", bag), "Load the original garment bag first.");
        int n = b.count("size");
        if (!b.is("restoring")) b.save("restoring");
        for (int i = n - 1; i >= 0; --i)
        {
            obj_id piece = b.object("new" + i);
            local(piece);
            if (same(piece, getObjectInSlot(player, b.value("slot" + i)))) removeToBag(player, piece, bag);
            need(same(bag, getContainedBy(piece)), "Find the original replacement in its reserved bag.");
        }
        for (int i = n - 1; i >= 0; --i)
        {
            String slot = b.value("slot" + i);
            obj_id worn = getObjectInSlot(player, slot);
            if (!b.has("old" + i)) need(!isIdValid(worn), "An originally empty slot changed during restoration.");
            else if (!b.owns("old" + i, worn)) wearFromBag(player, bag, b.object("old" + i), slot);
        }
        return b.save("restored");
    }

    public static Receipt changeCostume(String id, obj_id player, long revision, obj_id[] garments) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M062");
        Book b = new Book(rule, player);
        b.issuance();
        b.expect(revision);
        b.phase("empty", "restored", "dressed");
        peaceful(player);
        obj_id bag = inventory(player);
        String[] slots = b.terms.list("slots"), templates = b.terms.list("wearables");
        need(garments != null && garments.length == slots.length, "Find every piece before changing costume.");
        b.rows.clear();
        b.put("bag", bag);
        b.put("size", slots.length);
        Set<String> seen = new HashSet<>();
        long volume = 0;
        for (int i = 0; i < slots.length; ++i)
        {
            String slot = slots[i];
            obj_id piece = garments[i], worn = getObjectInSlot(player, slot);
            stock(piece, bag, templates[i]);
            wearable(player, piece);
            int result = canPutInSlot(piece, player, slot);
            need(seen.add(code(piece)) && (result == CEC_SUCCESS || (isIdValid(worn) && result == CEC_SLOT_OCCUPIED)),
                "Use a distinct compatible garment for each slot.");
            b.put("slot" + i, slot);
            b.put("new" + i, piece);
            if (isIdValid(worn))
            {
                wearable(player, worn);
                spaceFor(worn, bag);
                int size = getVolume(worn);
                need(size >= 0 && same(player, getContainedBy(worn)) && seen.add(code(worn)),
                    "Check that the rehearsal garments occupy independent slots.");
                volume += size;
                b.put("old" + i, worn);
            }
        }
        need(volume <= getVolumeFree(bag), "Reserve room for all rehearsal clothes.");
        b.save("changing");
        try
        {
            for (int i = 0; i < slots.length; ++i)
                if (b.has("old" + i)) removeToBag(player, b.object("old" + i), bag);
            for (int i = 0; i < slots.length; ++i)
                wearFromBag(player, bag, b.object("new" + i), slots[i]);
            for (int i = 0; i < slots.length; ++i)
                need(b.owns("new" + i, getObjectInSlot(player, slots[i])), "Two costume pieces interfere.");
        }
        catch (RuntimeException refusal)
        {
            return restore(b);
        }
        return b.save("dressed");
    }

    public static Receipt recoverCostume(String id, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M062");
        Book b = new Book(rule, player);
        if (!b.is("restoring") && !b.is("changing")) return b.receipt();
        peaceful(player);
        return restore(b);
    }

    /** Capacity must come from the authoritative repair or equipment handler. */
    public static Receipt selectSensors(String id, obj_id player, long revision, obj_id cell, int capacity,
                                        obj_id[] selected) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M087");
        Book b = new Book(rule, player);
        b.issuance();
        b.expect(revision);
        peaceful(player);
        String[] slots = b.terms.list("slots"), sensors = b.terms.list("sensors"), draw = b.terms.list("draw");
        need(capacity >= 0 && selected != null && selected.length <= slots.length, "Read the repaired cell and selected sensors again.");
        stock(cell, player, b.terms.value("cellType"));
        need(same(cell, getObjectInSlot(player, b.terms.value("cell"))), "Install the selected power cell.");
        Set<String> choices = new HashSet<>();
        for (obj_id device : selected) need(choices.add(code(device)), "Select each sensor once.");
        b.rows.clear();
        b.put("cell", cell);
        long total = 0;
        for (int i = 0; i < slots.length; ++i)
        {
            obj_id sensor = getObjectInSlot(player, slots[i]);
            if (!isIdValid(sensor) || !choices.remove(code(sensor))) continue;
            stock(sensor, player, sensors[i]);
            total += Integer.parseInt(draw[i]);
            b.put("sensor" + i, sensor);
        }
        need(choices.isEmpty() && total <= Math.min(capacity, b.terms.num("capacity")),
            "Choose installed sensors that fit the repaired cell.");
        b.put("draw", total);
        return b.save(total == 0 ? "off" : "powered");
    }

    private static boolean sensorSet(Book b, int capacity) throws InterruptedException
    {
        if (!b.is("powered")) return false;
        obj_id cell = getObjectInSlot(b.host, b.terms.value("cell"));
        boolean valid = b.current() && b.owns("cell", cell) && here(cell) &&
            b.terms.value("cellType").equals(getTemplateName(cell)) &&
            b.number("draw") <= Math.min(capacity, b.terms.num("capacity"));
        String[] slots = b.terms.list("slots"), templates = b.terms.list("sensors");
        for (int i = 0; valid && i < slots.length; ++i)
        {
            if (!b.has("sensor" + i)) continue;
            obj_id sensor = getObjectInSlot(b.host, slots[i]);
            valid = b.owns("sensor" + i, sensor) && here(sensor) && templates[i].equals(getTemplateName(sensor));
        }
        if (!valid) b.save("reselect");
        return valid;
    }

    public static Receipt inspectSensors(String id, obj_id player, int capacity) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M087");
        Book b = new Book(rule, player);
        sensorSet(b, capacity);
        return b.receipt();
    }

    public static boolean powersSensor(String id, obj_id player, int capacity, obj_id sensor) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M087");
        Book b = new Book(rule, player);
        actor(player);
        if (!sensorSet(b, capacity)) return false;
        for (int i = 0; i < b.terms.list("slots").length; ++i)
            if (b.owns("sensor" + i, sensor)) return true;
        return false;
    }

    private static void channelPartners(obj_id donor, obj_id ally)
    {
        actor(ally);
        local(ally);
        withinReach(donor, ally);
        obj_id group = getGroupObject(donor);
        need(!same(ally, donor) && isIdValid(group) && same(group, getGroupObject(ally)),
            "Stand beside a different ally in your group.");
    }

    public static Receipt beginChannel(String id, obj_id donor, long revision, obj_id ally, int requested) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M124");
        Book b = new Book(rule, donor);
        b.issuance();
        b.expect(revision);
        if (b.is("channeling") && now() >= b.number("until")) return b.save("ended");
        b.phase("empty", "ended", "transferred", "restored");
        channelPartners(donor, ally);
        need(requested > 0 && requested <= b.terms.num("limit"), "Choose a permitted amount of Force power.");
        b.rows.clear();
        b.put("ally", ally);
        b.put("requested", requested);
        b.put("until", now() + b.terms.num("duration"));
        return b.save("channeling");
    }

    /** A single live ability tick supplies active. Never infer completion from later regenerated balances. */
    public static Receipt resolveChannel(String id, obj_id donor, long channelRevision, boolean active) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M124");
        Book b = new Book(rule, donor);
        if (!b.is("channeling")) return b.receipt();
        b.expect(channelRevision);
        if (!active || !b.current() || now() >= b.number("until")) return b.save("ended");
        obj_id ally = b.object("ally");
        channelPartners(donor, ally);
        int from = getForcePower(donor), to = getForcePower(ally), max = getMaxForcePower(ally);
        need(from >= 0 && from <= getMaxForcePower(donor) && to >= 0 && to <= max,
            "Wait for both Force pools to become available.");
        int amount = Math.min(b.count("requested"), Math.min(from, max - to));
        if (amount == 0) return b.save("ended");
        b.put("beforeDonor", from);
        b.put("beforeAlly", to);
        b.put("attempt", amount);
        b.save("movingPower");
        if (now() >= b.number("until") || getForcePower(donor) != from || getForcePower(ally) != to ||
            getMaxForcePower(ally) != max) return b.save("ended");
        setForcePower(donor, from - amount);
        int remaining = getForcePower(donor);
        if (remaining == from) return b.save("ended");
        need(remaining == from - amount, "Reconcile the original Force debit before another channel.");
        boolean attemptedCredit = getForcePower(ally) == to && getMaxForcePower(ally) >= to + amount;
        if (attemptedCredit)
        {
            setForcePower(ally, to + amount);
            if (getForcePower(ally) == to + amount && getForcePower(donor) == from - amount)
            {
                b.put("applied", amount);
                return b.save("transferred");
            }
        }
        need((!attemptedCredit || getForcePower(ally) == to) && getForcePower(donor) == from - amount,
            "The channel result is uncertain. Reconcile both original pools.");
        setForcePower(donor, from);
        need(getForcePower(donor) == from, "Reconcile the interrupted channel before granting more power.");
        return b.save("restored");
    }
}
