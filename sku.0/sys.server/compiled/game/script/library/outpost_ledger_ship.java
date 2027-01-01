package script.library;

import java.util.HashSet;
import java.util.Set;
import script.obj_id;
import script.library.outpost_release.Entry;

/**
 * Persistent reservation on the pilot for a docked ship. The native ship
 * stores an installed descriptor, not the consumed component's NetworkId.
 * Neither pseudo-installation nor an overloaded container is used here.
 */
public final class outpost_ledger_ship extends outpost_ledger
{
    private static void dock(Book b) throws InterruptedException
    {
        obj_id pilot = b.host, ship = b.object("ship"), terminal = b.object("terminal");
        peaceful(pilot);
        requirePeer(b.entry, terminal);
        withinReach(pilot, terminal);
        local(ship);
        need(b.owns("bag", inventory(pilot)) && b.value("chassis").equals(getShipChassisType(ship)),
            "Use the original bag and docked chassis.");
        obj_id device = getContainedBy(ship);
        local(device);
        need(!isInSecureTrade(device) && getGameObjectType(device) == GOT_data_ship_control_device &&
            same(utils.getDatapad(pilot), getContainedBy(device)) &&
            same(ship, space_transition.getShipFromShipControlDevice(device)) &&
            space_utils.hasShipControlDeviceCertification(pilot, device),
            "Store your certified ship in its control device in your datapad.");
    }

    private static String condition(obj_id ship, int slot)
    {
        return getShipComponentCrc(ship, slot) + "/" + getShipComponentMass(ship, slot) +
            "/" + getShipComponentHitpointsCurrent(ship, slot) + "/" + getShipComponentHitpointsMaximum(ship, slot) +
            "/" + getShipComponentArmorHitpointsCurrent(ship, slot) + "/" + getShipComponentArmorHitpointsMaximum(ship, slot);
    }

    private static void checkParts(Book b, boolean reserving) throws InterruptedException
    {
        dock(b);
        obj_id ship = b.object("ship"), bag = b.object("bag");
        String[] parts = b.terms.list("parts"), originals = b.terms.list("originals");
        int[] slots = getShipChassisSlots(ship);
        need(slots != null, "Load the chassis slot list.");
        Set<Integer> available = new HashSet<>();
        for (int slot : slots) available.add(slot);
        long volume = 0;
        double mass = getChassisComponentMassCurrent(ship), max = getChassisComponentMassMaximum(ship);
        need(Double.isFinite(mass) && mass >= 0 && Double.isFinite(max) && max >= mass, "Review the current chassis mass.");
        for (int i = 0; i < parts.length; ++i)
        {
            int slot = b.count("slot" + i);
            obj_id piece = b.object("new" + i);
            stock(piece, bag, parts[i]);
            need(available.remove(slot) && isShipSlotInstalled(ship, slot) &&
                originals[i].equals(getShipComponentDescriptorCrcName(getShipComponentCrc(ship, slot))) &&
                !isShipComponentDisabled(ship, slot), "Check the approved original component in each slot.");
            int crc = getShipComponentDescriptorCrc(piece);
            need(crc != 0 && hasCertificationsForItem(b.host, piece) &&
                hasObjVar(piece, "ship_comp.mass") && shipCanInstallComponent(ship, slot, piece),
                "Check each chosen component and its certification.");
            float next = space_crafting.getComponentMass(piece), old = getShipComponentMass(ship, slot);
            need(Float.isFinite(next) && Float.isFinite(old) && old >= 0 && next >= 0,
                "Review the measured mass of each part.");
            mass += (double) next - old;
            volume += b.count("space" + i);
            if (reserving)
            {
                b.put("original" + i, condition(ship, slot));
                b.put("oldCrc" + i, getShipComponentCrc(ship, slot));
                b.put("newCrc" + i, crc);
                b.put("mass" + i, next);
            }
            else
                need(b.value("original" + i).equals(condition(ship, slot)) && b.count("newCrc" + i) == crc &&
                    b.value("mass" + i).equals(Float.toString(next)), "The reserved ship or part changed. Review it again.");
        }
        need(mass >= 0 && mass <= max && volume <= getVolumeFree(bag),
            "Reserve enough storage for all returned parts and keep the finished ship within its mass limit.");
    }

    public static Receipt reserveRefit(String id, obj_id pilot, long revision, obj_id terminal, obj_id ship,
                                       obj_id[] parts) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M430");
        Book b = new Book(rule, pilot);
        b.issuance();
        b.expect(revision);
        b.phase("empty", "cancelled", "refitted", "restored");
        String[] slots = b.terms.list("slots"), space = b.terms.list("space");
        need(parts != null && parts.length == slots.length, "Choose every part for the preset.");
        b.rows.clear();
        b.put("ship", ship);
        b.put("terminal", terminal);
        b.put("bag", inventory(pilot));
        b.put("chassis", b.terms.value("chassis"));
        b.put("size", slots.length);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < slots.length; ++i)
        {
            need(seen.add(code(parts[i])), "Select a separate physical part for each slot.");
            b.put("new" + i, parts[i]);
            b.put("slot" + i, slots[i]);
            b.put("space" + i, space[i]);
        }
        checkParts(b, true);
        return b.save("reserved");
    }

    // Record intent before entering a destructive native call. A crash in
    // that gap needs the ship and inventory records, never a guessed new ID.
    private static void remove(Book b, int i, boolean undo)
    {
        obj_id ship = b.object("ship"), bag = b.object("bag");
        int slot = b.count("slot" + i), crc = b.count((undo ? "newCrc" : "oldCrc") + i);
        need(isShipSlotInstalled(ship, slot) && getShipComponentCrc(ship, slot) == crc,
            "The installed descriptor changed. Inspect the ship first.");
        String tag = (undo ? "returned" : "old") + i;
        b.put("work", tag);
        b.save(b.state);
        obj_id result = shipUninstallComponent(b.host, ship, slot, bag);
        if (!isIdValid(result) && isShipSlotInstalled(ship, slot) && getShipComponentCrc(ship, slot) == crc)
        {
            b.drop("work");
            b.save(b.state);
            throw new IllegalArgumentException("The original part is still installed.");
        }
        need(here(result) && same(getContainedBy(result), bag) && !isShipSlotInstalled(ship, slot) &&
            crc == getShipComponentDescriptorCrc(result), "Reconcile the server's uninstall result.");
        b.put(tag, result);
        b.drop("work");
        b.save(b.state);
        if (!undo) need(getVolume(result) <= b.count("space" + i), "Review the approved storage allowance.");
    }

    private static void install(Book b, int i, boolean undo)
    {
        obj_id ship = b.object("ship"), piece = b.object((undo ? "old" : "new") + i);
        int slot = b.count("slot" + i), crc = b.count((undo ? "oldCrc" : "newCrc") + i);
        need(here(piece) && same(getContainedBy(piece), b.object("bag")) && !isInSecureTrade(piece) &&
            !isShipSlotInstalled(ship, slot) && crc == getShipComponentDescriptorCrc(piece) &&
            shipCanInstallComponent(ship, slot, piece), "Find the exact reserved component and its open slot.");
        String tag = (undo ? "replaced" : "installed") + i;
        b.put("work", tag);
        b.save(b.state);
        boolean accepted = shipInstallComponent(b.host, ship, slot, piece);
        if (!accepted && !isShipSlotInstalled(ship, slot) && here(piece) && same(getContainedBy(piece), b.object("bag")))
        {
            b.drop("work");
            b.save(b.state);
            throw new IllegalArgumentException("The game declined the reserved component.");
        }
        need(accepted && isShipSlotInstalled(ship, slot) && getShipComponentCrc(ship, slot) == crc,
            "Reconcile the installation before consuming any more components.");
        b.put(tag, slot);
        b.drop("work");
        b.save(b.state);
    }

    private static Receipt restore(Book b) throws InterruptedException
    {
        need(!b.has("work"), "Reconcile the interrupted native call against the ship and inventory records.");
        dock(b);
        b.save("restoring");
        int n = b.count("size");
        for (int i = n - 1; i >= 0; --i)
            if (b.has("installed" + i) && !b.has("returned" + i)) remove(b, i, true);
        for (int i = n - 1; i >= 0; --i)
            if (b.has("old" + i) && !b.has("replaced" + i)) install(b, i, true);
        for (int i = 0; i < n; ++i)
            need(b.value("original" + i).equals(condition(b.object("ship"), b.count("slot" + i))),
                "Inspect the restored component condition.");
        return b.save("restored");
    }

    public static Receipt confirmRefit(String id, obj_id pilot, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M430");
        Book b = new Book(rule, pilot);
        b.issuance();
        b.expect(revision);
        b.phase("reserved");
        checkParts(b, false);
        int n = b.count("size");
        b.save("refitting");
        try
        {
            for (int i = 0; i < n; ++i) remove(b, i, false);
            for (int i = 0; i < n; ++i) install(b, i, false);
        }
        catch (IllegalArgumentException refusal)
        {
            if (b.has("work")) throw refusal;
            return restore(b);
        }
        return b.save("refitted");
    }

    public static Receipt recoverRefit(String id, obj_id pilot, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M430");
        Book b = new Book(rule, pilot);
        b.expect(revision);
        if (b.is("reserved")) return b.save("cancelled");
        if (b.is("restoring") || b.is("refitting")) return restore(b);
        return b.receipt();
    }

    public static Receipt inspectRefit(String id, obj_id pilot) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M430");
        return new Book(rule, pilot).receipt();
    }
}
