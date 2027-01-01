package script.library;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Persistent item identity, draw, ingredient, project and publication rules. */
public final class outpost_ledger_goods extends outpost_ledger
{
    private outpost_ledger_goods() {}

    /** A run is one registered gallery vault. Each immutable sale reference
     * names one actual print, buyer, artist and ordinal for the life of the run. */
    public static Receipt buyPrint(String id, obj_id gallery, obj_id buyer, obj_id print,
        String sale, int confirmedPrice, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M005");
        Book b = new Book(rule, gallery);
        label(sale);
        int count = b.has("count") ? b.count("count") : 0;
        int number = 0;
        for (int i = 1; i <= count; ++i)
        {
            if (sale.equals(b.value("sale." + i))) number = i;
            else need(!b.owns("print." + i, print), "The print belongs to another sale.");
        }
        if (number == 0)
        {
            b.issuance();
            b.expect(revision);
            b.phase("empty", "delivered", "retired");
            withinReach(buyer, gallery);
            tradeable(print);
            stock(print, gallery, b.terms.value("print"));
            obj_id artist = b.terms.object("artist");
            need(playerExists(artist) && !same(buyer, artist) && confirmedPrice == b.terms.num("price") &&
                count < b.terms.num("limit") && !hasObjVar(print, "outpost.print.serial") &&
                getBankBalance(buyer) >= confirmedPrice && hasScript(gallery, "outpost.ledger.account"),
                "Check the artist, price and remaining edition numbers.");
            spaceFor(print, inventory(buyer));
            number = count + 1;
            String artistName = getPlayerName(artist);
            need(artistName != null && artistName.matches("[a-zA-Z][a-zA-Z'-]{0,62}"),
                "Resolve the artist's registered character name before reserving a print.");
            b.put("artist", artist);
            b.put("artistName." + number, artistName);
            b.put("limit", b.terms.num("limit"));
            b.put("price", confirmedPrice);
            b.put("count", number);
            b.put("sale." + number, sale);
            b.put("print." + number, print);
            b.put("buyer." + number, buyer);
            b.save("reserved");
        }
        need(b.owns("buyer." + number, buyer) && b.owns("print." + number, print) && confirmedPrice == b.count("price"),
            "That sale is bound to a different buyer, print or price.");
        if (b.has("retired." + number)) return b.receipt();
        if (b.has("moved.print" + number))
            return number == count && b.is("reserved") ? b.save("delivered") : b.receipt();
        String[] stamp = printStamp(b, number);
        String key = "outpost.print.serial";
        local(print);
        if (!hasObjVar(print, key))
            need(same(gallery, getContainedBy(print)) && setObjVar(print, key, stamp), "Keep the print reserved for numbering.");
        need(Arrays.equals(stamp, getStringArrayObjVar(print, key)), "The print has another edition stamp.");
        if (b.pending()) return b.receipt();
        if (!b.has("paid.print" + number))
        {
            b.issuance();
            withinReach(buyer, gallery);
            tradeable(print);
            stock(print, gallery, b.terms.value("print"));
            need(playerExists(b.object("artist")), "The original artist account must be available.");
            b.pay("print" + number, buyer, b.object("artist"), confirmedPrice);
            return b.receipt();
        }
        withinReach(buyer, gallery);
        need(hasObjVar(print, "outpost.print.paid") || setObjVar(print, "outpost.print.paid", sale),
            "Keep the paid print in custody pending sign-off.");
        need(sale.equals(getStringObjVar(print, "outpost.print.paid")), "Resolve the original print sale.");
        b.move("print" + number, print, gallery, inventory(buyer));
        return b.save("delivered");
    }

    private static String[] printStamp(Book b, int n)
    {
        return new String[]{code(b.host), b.entry.id, code(b.object("artist")), Integer.toString(n), b.value("sale." + n),
            code(b.object("print." + n)), b.value("limit"), b.value("artistName." + n)};
    }

    /** On the actual print. Never replace the original crafter or expose a bank record. */
    public static String printSignature(String id, obj_id print) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M005");
        outpost_extension.authorize(rule, print);
        local(print);
        if (!hasObjVar(print, "outpost.print.paid") || !hasObjVar(print, "outpost.print.serial")) return null;
        String[] stamp = getStringArrayObjVar(print, "outpost.print.serial");
        need(stamp != null && stamp.length == 8 && rule.id.equals(stamp[1]) && code(print).equals(stamp[5]) &&
            stamp[4].equals(getStringObjVar(print, "outpost.print.paid")) &&
            stamp[7].matches("[a-zA-Z][a-zA-Z'-]{0,62}"), "Inspect the original print receipt.");
        int number = Integer.parseInt(stamp[3]), limit = Integer.parseInt(stamp[6]);
        need(number > 0 && limit >= number && limit <= 32, "Inspect the original edition number.");
        return "Gallery print " + number + " of " + limit + " signed by " + stamp[7];
    }

    /** An abandoned number remains retired even when its print never left the gallery. */
    public static Receipt retirePrint(String id, obj_id gallery, obj_id actor, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M005");
        Book b = new Book(rule, gallery);
        b.expect(revision);
        b.phase("reserved");
        withinReach(actor, gallery);
        int n = b.count("count");
        need(!b.pending() && !b.has("paid.print" + n) && !b.has("move") &&
            (b.owns("buyer." + n, actor) || b.owns("artist", actor)) &&
            same(gallery, getContainedBy(b.object("print." + n))), "Resolve the original payment and custody first.");
        obj_id print = b.object("print." + n);
        local(print);
        if (!hasObjVar(print, "outpost.print.serial"))
            need(setObjVar(print, "outpost.print.serial", printStamp(b, n)), "Keep this number reserved.");
        need(Arrays.equals(printStamp(b, n), getStringArrayObjVar(print, "outpost.print.serial")),
            "Check the original print before retiring it.");
        b.put("retired." + n, actor);
        return b.save("retired");
    }

    private static boolean lamp(Book b, obj_id operator, obj_id fixture, obj_id cell)
    {
        return peer(b.entry, fixture) && same(cell, getContainedBy(fixture)) &&
            getGameObjectType(fixture) == GOT_misc_furniture && getContainerType(fixture) == 0 &&
            b.terms.value("lamp").equals(getTemplateName(fixture)) && !isInSecureTrade(fixture) &&
            canManipulate(operator, fixture, true, true, travel.MAXIMUM_TERMINAL_DISTANCE, false);
    }

    public static Receipt bindStage(String id, obj_id desk, obj_id operator, obj_id[] fixtures, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M017");
        Book b = new Book(rule, desk);
        b.issuance();
        b.expect(revision);
        b.phase("empty", "ready");
        obj_id building = room(operator, desk, true);
        obj_id cell = getContainedBy(desk);
        matchingTemplate(desk, b.terms.value("switch"));
        Entry parent = outpost_extension.binding(rule);
        exact(parent, "verb", "set-power");
        exact(parent, "parameters", "owner-only");
        exact(parent, "provider", b.terms.value("switch"));
        need(fixtures != null && fixtures.length > 0 && fixtures.length <= b.terms.num("limit"), "Choose the stage lamps.");
        Set<obj_id> ids = new HashSet<>();
        String last = b.rows.get("last");
        b.rows.clear();
        if (last != null) b.put("last", last);
        b.put("room", cell);
        b.put("building", building);
        b.put("operator", operator);
        b.put("count", fixtures.length);
        for (int i = 0; i < fixtures.length; i++)
        {
            obj_id light = fixtures[i];
            need(!same(light, desk) && ids.add(light) && lamp(b, operator, light, cell),
                "Use distinct, approved fixtures under your control in this room.");
            b.put("lamp." + i, light);
        }
        return b.save("ready");
    }

    /** Native furniture power only. A missing or moved fixture stays suspended
     * until the stage operator explicitly registers the group again. */
    public static Receipt lightStage(String id, obj_id desk, obj_id operator, boolean on, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M017");
        Book b = new Book(rule, desk);
        b.issuance();
        Entry parent = outpost_extension.binding(rule);
        exact(parent, "states", on ? "off" : "on");
        exact(parent, "transition", on ? "on" : "off");
        peaceful(operator);
        outpost_items_house.fixture(desk);
        obj_id building = room(operator, desk, true);
        obj_id cell = getContainedBy(desk);
        need(b.owns("room", cell) && b.owns("building", building) && b.owns("operator", operator) &&
            b.terms.value("switch").equals(getTemplateName(desk)), "Register the stage switch in its current room.");
        if (b.is("ready"))
        {
            b.expect(revision);
            need(outpost_items_house.canSwitch(parent, desk), "Use the approved switch direction.");
            b.put("switchRevision", outpost_items_house.switchRevision(desk));
            long time = System.currentTimeMillis();
            need(!b.has("last") || time - b.number("last") >= parent.number("cooldown"), "The stage switch is cooling down.");
            b.put("power", on ? 1 : 0);
            b.put("last", time);
            b.save("switching");
        }
        b.phase("switching");
        need(on == (b.count("power") == 1), "Complete the previous lighting change first.");
        if (hasCondition(desk, CONDITION_ON) != on)
            outpost_items_house.changePower(parent, desk, b.number("switchRevision"), parent.number("cooldown"), on);
        need(outpost_items_house.switchRevision(desk) > b.number("switchRevision"),
            "Reconcile the signed switch before applying its group.");
        for (int i = 0; i < b.count("count"); i++)
        {
            String blocked = "suspended." + i;
            if (b.has(blocked)) continue;
            obj_id light = b.object("lamp." + i);
            if (!lamp(b, operator, light, cell))
            {
                b.put(blocked, 1);
                continue;
            }
            if (hasCondition(light, CONDITION_ON) != on &&
                (!(on ? setCondition(light, CONDITION_ON) : clearCondition(light, CONDITION_ON)) ||
                hasCondition(light, CONDITION_ON) != on))
                b.put(blocked, 1);
            else sendDirtyObjectMenuNotification(light);
        }
        return b.save("ready");
    }

    /** The sealed pack is a server-managed closed container. Capture the
     * pool while manufacturing it, before sale or release of a later pool. */
    public static Receipt sealPack(String id, obj_id pack) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M033");
        Book b = new Book(rule, pack);
        if (!b.is("empty")) return b.receipt();
        matchingTemplate(pack, b.terms.value("pack"));
        String[] pool = b.terms.list("pool");
        for (int i = 0; i < pool.length; ++i) b.put("pool." + i, pool[i]);
        b.put("size", pool.length);
        return b.save("sealed");
    }

    public static Receipt openPack(String id, obj_id pack, obj_id holder) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M033");
        Book b = new Book(rule, pack);
        b.phase("sealed", "drawn", "delivered");
        if (b.is("delivered")) return b.receipt();
        obj_id bag = directInventory(holder, pack);
        if (b.is("sealed"))
        {
            List<obj_id> eligible = new ArrayList<>();
            obj_id[] contents = getContents(pack);
            need(contents != null, "Keep the pack sealed until its original pool is loaded.");
            for (int i = 0; i < b.count("size"); ++i)
            {
                String template = b.value("pool." + i);
                for (obj_id candidate : contents)
                    if (here(candidate) && isObjectPersisted(candidate) && same(pack, getContainedBy(candidate)) &&
                        template.equals(getTemplateName(candidate)) && !isInSecureTrade(candidate))
                    {
                        eligible.add(candidate);
                        break;
                    }
            }
            need(eligible.size() >= 3, "Restore three distinct eligible cards from this pack's original pool.");
            for (int i = 0; i < 3; ++i)
            {
                obj_id card = eligible.remove(rand(0, eligible.size() - 1));
                b.put("card." + i, card);
                b.put("kind." + i, getTemplateName(card));
            }
            b.put("holder", holder);
            b.put("bag", bag);
            b.save("drawn");
        }
        need(b.owns("holder", holder) && b.owns("bag", bag), "Use the original delivery inventory.");
        for (int i = 0; i < 3; ++i)
        {
            if (b.has("moved.card" + i)) continue;
            obj_id item = b.object("card." + i);
            local(item);
            need(b.value("kind." + i).equals(getTemplateName(item)), "Restore the reserved card, without rerolling.");
            b.move("card" + i, item, pack, bag);
        }
        return b.save("delivered");
    }

    /** The server supplies a verified hit and the original weapon after
     * native wear. A marker is never the source of an extra spear. */
    public static Receipt registerThrow(String id, obj_id vault, obj_id hunter, obj_id spear, obj_id prey,
        obj_id marker, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M072");
        Book b = new Book(rule, vault);
        b.issuance();
        if (!b.is("reserving"))
        {
            b.phase("empty", "recovered");
            b.expect(revision);
            obj_id bag = directInventory(hunter, spear);
            stock(spear, bag, b.terms.value("weapon"));
            need(here(prey) && isNpcCreature(prey) && here(marker) && isInWorld(marker) &&
                b.terms.value("prey").equals(getTemplateName(prey)) && getHitpoints(spear) > 0,
                "Bind the original worn spear to this prey and recovery marker.");
            spaceFor(spear, vault);
            b.rows.clear();
            b.put("hunter", hunter);
            b.put("spear", spear);
            b.put("prey", prey);
            b.put("marker", marker);
            b.put("wear", getHitpoints(spear));
            b.put("bag", bag);
            b.save("reserving");
        }
        need(b.owns("hunter", hunter) && b.owns("spear", spear) && b.owns("prey", prey) &&
            b.owns("marker", marker), "Finish the previous throw.");
        need(here(spear) && getHitpoints(spear) == b.count("wear"), "The reserved spear's condition changed.");
        if (!same(vault, getContainedBy(spear))) directInventory(hunter, spear);
        b.move("reserve", spear, b.object("bag"), vault);
        return b.save("thrown");
    }

    public static Receipt preyDown(String id, obj_id vault, obj_id prey) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M072");
        Book b = new Book(rule, vault);
        b.phase("thrown", "recoverable");
        need(b.owns("prey", prey) && here(prey) && isDead(prey), "Wait for the registered prey's death event.");
        return b.is("recoverable") ? b.receipt() : b.save("recoverable");
    }

    public static Receipt recoverSpear(String id, obj_id vault, obj_id hunter, obj_id markerOrDesk)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M072");
        Book b = new Book(rule, vault);
        need(b.owns("hunter", hunter), "The original thrower owns this recovery.");
        if (b.is("recovered")) return b.receipt();
        b.phase("recoverable");
        withinReach(hunter, markerOrDesk);
        if (!b.owns("marker", markerOrDesk)) requirePeer(rule, markerOrDesk);
        obj_id spear = b.object("spear");
        if (!b.has("moved.return"))
            need(here(spear) && getHitpoints(spear) == b.count("wear"), "Reconcile the original spear and its wear.");
        b.move("return", spear, vault, inventory(hunter));
        return b.save("recovered");
    }

    public static Receipt spearDestroyed(String id, obj_id vault, obj_id spear) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M072");
        Book b = new Book(rule, vault);
        b.phase("thrown", "recoverable");
        need(b.owns("spear", spear) && spear.isAuthoritative() && spear.isBeingDestroyed() &&
            !b.has("move") && !b.has("moved.return"), "Only confirmed destruction of the reserved spear records loss.");
        return b.save("lost");
    }


    private static int quantity(obj_id stack)
    {
        return isResourceContainer(stack) ? getResourceContainerQuantity(stack) : getCount(stack);
    }

    static int checkedMilkQuantity(Book b, obj_id stack)
    {
        local(stack);
        matchingTemplate(stack, b.terms.value("batch"));
        need(isResourceContainer(stack) ? b.owns("resource", getResourceContainerResourceType(stack)) : !b.has("resource"),
            "The portion belongs to a different resource lot.");
        return quantity(stack);
    }

    /** One persistent production lot, shared by all of its native portions. */
    public static Receipt registerMilk(String id, obj_id lot, obj_id original) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M098");
        Book b = new Book(rule, lot);
        if (!b.is("empty")) return b.receipt();
        local(original);
        matchingTemplate(original, b.terms.value("batch"));
        int units = quantity(original);
        need(units > 0, "Use a measurable milk stack.");
        if (isResourceContainer(original)) b.put("resource", getResourceContainerResourceType(original));
        b.put("original", original);
        b.put("units." + code(original), units);
        b.put("expires", now() + b.terms.num("lifetime"));
        return b.save("fresh");
    }

    /** Call on the native split result, before releasing either portion. */
    public static Receipt splitMilk(String id, obj_id lot, obj_id source, obj_id portion, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M098");
        Book b = new Book(rule, lot);
        b.issuance();
        b.expect(revision);
        String a = "units." + code(source), c = "units." + code(portion);
        int first = checkedMilkQuantity(b, source), second = checkedMilkQuantity(b, portion);
        need(!b.has(c) && first > 0 && second > 0 && (long)first + second == b.count(a) &&
            same(getContainedBy(source), getContainedBy(portion)) && b.rows.size() < 200,
            "Keep both pieces of this lot together until their split is confirmed.");
        b.put(a, first);
        b.put(c, second);
        return b.save(b.is("sour") || now() >= b.number("expires") ? "sour" : "fresh");
    }

    /** Run at the actual crafting commit, before any native ingredient debit. */
    public static boolean acceptsMilk(String id, obj_id lot, obj_id crafter, obj_id portion, String recipe,
        int units) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M098");
        Book b = new Book(rule, lot);
        b.issuance();
        actor(crafter);
        String key = "units." + code(portion);
        int available = checkedMilkQuantity(b, portion);
        if (!b.has(key) || available < units || units < 1 || available != b.count(key) ||
            !same(crafter, utils.getContainingPlayer(portion)) || isInSecureTrade(portion)) return false;
        if (!b.is("sour") && now() >= b.number("expires")) b.save("sour");
        return b.terms.value(b.is("sour") ? "sour" : "fresh").equals(recipe);
    }

    /** The normal ingredient consumer reports the remaining quantity. A
     * missing or increased count cannot create a newly fresh batch. */
    public static Receipt usedMilk(String id, obj_id lot, obj_id portion, int spent, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M098");
        Book b = new Book(rule, lot);
        b.expect(revision);
        String key = "units." + code(portion);
        int left = b.count(key) - spent;
        need(spent > 0 && left >= 0, "Invalid recipe quantity.");
        if (left > 0)
        {
            need(checkedMilkQuantity(b, portion) == left, "Reconcile the remaining milk quantity.");
            b.put(key, left);
        }
        else
        {
            need(portion.isAuthoritative() && (portion.isBeingDestroyed() || here(portion) && quantity(portion) == 0),
                "Verify the final native ingredient consumption before clearing this portion.");
            b.drop(key);
        }
        return b.save(b.state);
    }

    static final String GENE = "outpost.lineage";

    /** Call immediately before the four verified enzymes for a real native
     * session are consumed. DNA and enzymes do not coexist with a finished egg. */
    public static Receipt beginIncubation(String id, obj_id registry, obj_id station, obj_id breeder,
                                         obj_id[] enzymes, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M134");
        Book b = new Book(rule, registry);
        b.issuance();
        b.phase("empty", "incubating");
        b.expect(revision);
        requirePeer(rule, station);
        actor(breeder);
        need(incubator.validateActiveUser(station, breeder) && beast_lib.isBeastMaster(breeder) &&
            incubator.hasPowerForSession(station), "Check the active breeder and powered incubator.");
        int session = incubator.getCurrentSessionNumber(station);
        obj_id dna = incubator.getStationDnaInInventory(station);
        local(dna);
        need(same(dna, getObjIdObjVar(station, incubator.STATION_DNA_ID)) &&
            hasObjVar(dna, incubator.DNA_TEMPLATE_OBJVAR) && hasObjVar(dna, incubator.DNA_PARENT_TEMPLATE) &&
            session > 0 && session < incubator.SESSIONS_TO_HATCH && enzymes != null && enzymes.length == 4,
            "Use the original station sample and four populated enzyme slots.");
        if (b.is("empty"))
        {
            b.put("station", station);
            b.put("breeder", breeder);
            b.put("sample", dna);
            b.put("dna", incubator.getDnaCreatureTemplate(dna));
            b.put("parentType", incubator.getDnaParentCreature(dna));
            b.put("origin", rule.fingerprint);
            b.put("generation", rule.value("revision"));
            b.put("completed", 0);
        }
        need(b.owns("station", station) && b.owns("breeder", breeder) && b.owns("sample", dna) &&
            b.count("dna") == incubator.getDnaCreatureTemplate(dna) &&
            b.value("parentType").equals(incubator.getDnaParentCreature(dna)) && session == b.count("completed") + 1,
            "Resume the original sample, breeder and next confirmed session.");
        String[] approved = b.terms.list("enzymes"), colors = b.terms.list("colors");
        int offset = (session - 1) * 4;
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < offset; ++i) seen.add(b.value("enzyme." + i));
        for (int slot = 0; slot < 4; ++slot)
        {
            int index = offset + slot;
            obj_id enzyme = enzymes[slot];
            local(enzyme);
            need(seen.add(code(enzyme)) && !isInSecureTrade(enzyme) && utils.isNestedWithin(enzyme, breeder) &&
                approved[index].equals(getTemplateName(enzyme)), "Review each approved enzyme and its owner.");
            boolean eligible = slot == 3 ? incubator.isSkillEnzyme(enzyme) :
                slot == 1 ? incubator.isStatEnzyme(enzyme) : incubator.isQualityEnzyme(enzyme);
            int color = slot != 3 && incubator.hasEnzymeColor(enzyme) ? incubator.getEnzyemColor(enzyme) : 0;
            need(eligible && color == Integer.parseInt(colors[index]), "Check each native enzyme role and color.");
            b.put("enzyme." + index, enzyme);
            b.put("template." + index, approved[index]);
            b.put("color." + index, color);
        }
        b.put("session", session);
        if (same(registry, station) && hasObjVar(station, "outpost.ledgerIncubation"))
            b.put("powerBefore", incubator.getStationPowerAmount(station));
        return b.save("mixing");
    }

    /** A native session advance proves completion. Cancellation requires all
     * four unconsumed originals in the active breeder's possession. */
    public static Receipt finishIncubation(String id, obj_id registry, obj_id station, long capture,
                                          boolean cancelled) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M134");
        Book b = new Book(rule, registry);
        b.phase("mixing");
        b.expect(capture);
        local(station);
        int session = b.count("session");
        need(b.owns("station", station) && b.owns("sample", getObjIdObjVar(station, incubator.STATION_DNA_ID)) &&
            incubator.getCurrentSessionNumber(station) == session + (cancelled ? 0 : 1),
            "Verify the original station, sample and actual session result.");
        if (b.has("powerBefore"))
            need(b.count("powerBefore") - (cancelled ? 0 : incubator.POWER_PER_SESSION) ==
                incubator.getStationPowerAmount(station), "Confirm the station's actual power usage.");
        for (int index = (session - 1) * 4; index < session * 4; ++index)
        {
            obj_id enzyme = b.object("enzyme." + index);
            if (cancelled)
            {
                local(enzyme);
                need(utils.isNestedWithin(enzyme, b.object("breeder")), "Confirm every enzyme is still with the breeder.");
                b.drop("enzyme." + index, "template." + index, "color." + index);
            }
            else
                need(!exists(enzyme) || enzyme.isBeingDestroyed(), "Wait for the committed native enzyme consumption.");
        }
        b.drop("session", "powerBefore");
        if (!cancelled) b.put("completed", session);
        return b.save(b.count("completed") == incubator.SESSIONS_TO_HATCH - 1 ? "incubated" : "incubating");
    }

    private static void bonuses(Book b, int[] values, boolean record)
    {
        need(values != null && values.length == beast_lib.ARRAY_BEAST_INCUBATION_STATS.length,
            "Resolve the complete native incubation result.");
        if (record) b.put("bonusCount", values.length);
        else need(b.count("bonusCount") == values.length, "Restore the original incubation fields.");
        for (int i = 0; i < values.length; ++i)
        {
            String key = "bonus." + i;
            if (record)
            {
                b.put("attribute." + i, beast_lib.ARRAY_BEAST_INCUBATION_STATS[i]);
                b.put(key, values[i]);
            }
            else
                need(b.value("attribute." + i).equals(beast_lib.ARRAY_BEAST_INCUBATION_STATS[i]) &&
                    b.count(key) == values[i], "Restore the original ordered beast bonuses.");
        }
    }

    /** After initializeEgg has populated the physical egg and before release. */
    public static Receipt sealLineage(String id, obj_id registry, obj_id station, obj_id egg) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M134");
        Book b = new Book(rule, registry);
        need(b.owns("station", station), "Use the original incubator.");
        if (b.is("sealed") || b.is("hatched"))
        {
            need(b.owns("egg", egg), "This registry already holds another egg.");
            return b.receipt();
        }
        b.issuance();
        b.phase("incubated", "allocated", "sealing");
        stock(egg, station, b.terms.value("egg"));
        if (b.has("allocation"))
            need(b.owns("allocation", egg) && b.count("species") == getIntObjVar(egg, beast_lib.OBJVAR_BEAST_TYPE),
                "Resolve the original allocated egg and species.");
        need(b.value("parentType").equals(getStringObjVar(egg, beast_lib.OBJVAR_BEAST_PARENT)) &&
            hasObjVar(egg, beast_lib.OBJVAR_BEAST_TYPE) && hasObjVar(egg, beast_lib.OBJVAR_BEAST_HUE),
            "Wait for the initialized egg, original parent and native hue.");
        if (!b.is("sealing"))
        {
            need(!hasObjVar(egg, GENE), "This egg already has a registered lineage.");
            b.put("egg", egg);
            b.put("eggType", b.terms.value("egg"));
            b.put("beast", b.terms.value("beast"));
            b.put("type", getIntObjVar(egg, beast_lib.OBJVAR_BEAST_TYPE));
            b.put("hue", getIntObjVar(egg, beast_lib.OBJVAR_BEAST_HUE));
            bonuses(b, beast_lib.fillIncubationArray(egg, obj_id.NULL_ID), true);
            for (String trait : b.terms.list("traits"))
            {
                String key;
                switch (trait)
                {
                    case "aggression": key = beast_lib.OBJVAR_SKILL_AGGRESSION; break;
                    case "beastial_resilience": key = beast_lib.OBJVAR_SKILL_BEASTIAL_RESILIENCE; break;
                    case "cunning": key = beast_lib.OBJVAR_SKILL_CUNNING; break;
                    case "hunters_instinct": key = beast_lib.OBJVAR_SKILL_HUNTERS_INSTINCT; break;
                    case "intelligence": key = beast_lib.OBJVAR_SKILL_INTELLIGENCE; break;
                    case "survival": key = beast_lib.OBJVAR_SKILL_SURVIVAL; break;
                    default: throw new IllegalArgumentException("Unknown incubation result.");
                }
                need(hasObjVar(egg, key), "Restore the original egg's trait result.");
                b.put("trait." + trait, getIntObjVar(egg, key));
            }
            b.save("sealing");
        }
        need(b.owns("egg", egg), "Resume the original egg registration.");
        String[] link = {rule.id, code(registry), code(egg), b.value("origin")};
        if (!hasObjVar(egg, GENE)) need(setObjVar(egg, GENE, link), "Unable to preserve the original egg link.");
        need(Arrays.equals(link, getStringArrayObjVar(egg, GENE)), "Resolve the existing egg reference.");
        return b.save("sealed");
    }

    /** Replace the stock creation call on this signed path. Once native
     * allocation starts, a missing result is held for reconciliation and
     * can never cause a second createBCDFromEgg call. */
    public static Receipt hatchLineage(String id, obj_id registry, obj_id owner, obj_id egg)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M134");
        Book b = new Book(rule, registry);
        need(b.owns("egg", egg), "This lineage belongs to another egg.");
        if (b.is("hatched")) return b.receipt();
        boolean portable = b.has("allocation");
        need(!portable || same(registry, egg) && b.owns("allocation", egg),
            "Run the registered hatch on the original egg.");
        if (portable && !b.current())
        {
            need((long)b.count("generation") + 1 == rule.integer("revision") &&
                b.value("origin").equals(b.receipt().pin), "Reconcile the original approval revision.");
            outpost_extension.approvedMigration(rule, b.value("origin"));
        }
        String[] link = {rule.id, portable ? b.value("station") : code(registry), code(egg), b.value("origin")};
        if (b.is("sealed"))
        {
            directInventory(owner, egg);
            matchingTemplate(egg, b.value("eggType"));
            bonuses(b, beast_lib.fillIncubationArray(egg, obj_id.NULL_ID), false);
            String species = incubator.convertHashTypeToString(b.count("type"));
            need(species != null && !species.isEmpty(), "Restore the original beast species.");
            script.dictionary row = utils.dataTableGetRow(beast_lib.BEASTS_TABLE, species);
            need(row != null && b.value("beast").equals(beast_lib.INTANGIBLE_TEMPLATE_PREFIX + row.getString("template")) &&
                !callable.hasMaxStoredCombatPets(owner) && here(utils.getPlayerDatapad(owner)),
                "Restore the original beast mapping and make room in the datapad.");
            need(beast_lib.isBeastMaster(owner) && !incubator.isEggMountFlagged(egg) &&
                Arrays.equals(link, getStringArrayObjVar(egg, GENE)) &&
                b.value("parentType").equals(getStringObjVar(egg, beast_lib.OBJVAR_BEAST_PARENT)) &&
                hasObjVar(egg, beast_lib.OBJVAR_BEAST_HUE) && b.count("hue") >= 0 &&
                b.count("hue") == getIntObjVar(egg, beast_lib.OBJVAR_BEAST_HUE) &&
                b.count("type") == getIntObjVar(egg, beast_lib.OBJVAR_BEAST_TYPE),
                "Reconcile the original egg, parent and color before hatching.");
            outpost_ledger_incubation.hold(egg, owner);
            b.put("keeper", owner);
            b.save("creating");
            obj_id device = beast_lib.createBCDFromEgg(owner, egg);
            need(beast_lib.isValidBCD(device), "Inspect the original creation attempt before any retry.");
            b.put("device", device);
            b.save("linking");
        }
        b.phase("linking");
        obj_id device = b.object("device");
        need(b.owns("keeper", owner) && here(device) && same(utils.getPlayerDatapad(owner), getContainedBy(device)) &&
            b.value("beast").equals(getTemplateName(device)) && b.count("type") == getIntObjVar(device, beast_lib.OBJVAR_BEAST_TYPE) &&
            b.value("parentType").equals(getStringObjVar(device, beast_lib.OBJVAR_BEAST_PARENT)) &&
            hasObjVar(device, beast_lib.OBJVAR_BEAST_HUE) && b.count("hue") == getIntObjVar(device, beast_lib.OBJVAR_BEAST_HUE),
            "Hold the original beast device for lineage review.");
        bonuses(b, getIntArrayObjVar(device, beast_lib.OBJVAR_BEAST_INCUBATION_BONUSES), false);
        if (!hasObjVar(device, GENE)) need(setObjVar(device, GENE, link), "Keep the created beast device on hold.");
        need(Arrays.equals(link, getStringArrayObjVar(device, GENE)), "The beast has a different lineage.");
        directInventory(owner, egg);
        Receipt carried = portable ? b.carryLineage(device) : null;
        need(destroyObject(egg), "The original egg remains locked pending cleanup.");
        return portable ? carried : b.save("hatched");
    }

    /** Use instead of the stock one-item deposit when routing this approved
     * slot through the ledger. The native deposit owns both item consumption
     * and the initial permanent point of a previously empty collection. */
    public static Receipt depositRelic(String id, obj_id player, obj_id relic, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M271");
        Book b = new Book(rule, player);
        if (b.has("depositRevision") && b.number("depositRevision") == revision)
        {
            need(b.owns("relic", relic), "This deposit belongs to another physical relic.");
            if (!b.is("depositing")) return b.receipt();
        }
        else
        {
            b.issuance();
            b.expect(revision);
            b.phase("empty", "deposited", "released", "published");
            directInventory(player, relic);
            local(relic);
            String slot = b.terms.value("slot");
            need(hasObjVar(relic, pgc_quests.PGC_RELIC_SLOT_DATA_OBJVAR) &&
                hasScript(relic, "systems.player_quest.consume_relic"), "Use an actual Chronicle relic.");
            String[] fields = getStringObjVar(relic, pgc_quests.PGC_RELIC_SLOT_DATA_OBJVAR).split(":", -1);
            need(fields.length == 2 && !fields[0].isEmpty() && slot.equals(fields[1]) &&
                !hasCompletedCollection(player, fields[0]) && !hasCompletedCollectionSlot(player, slot),
                "Check this relic's exact slot and available credit capacity.");
            script.dictionary row = dataTableGetRow(storyteller.STORYTELLER_DATATABLE, getStaticItemName(relic));
            need(row != null && row.containsKey("relic_tier") && getEnhancedSkillStatisticModifierUncapped(player,
                pgc_quests.PGC_SKILLMOD_RELIC_QUALITY) >= row.getInt("relic_tier"), "Check the relic tier and Chronicler skill.");
            long before = getCollectionSlotValue(player, slot);
            int units = getCount(relic);
            need(before >= 0 && before < Long.MAX_VALUE && units > 0, "Check the original collection and stack.");
            b.put("depositRevision", revision);
            b.put("relic", relic);
            b.put("slot", slot);
            b.put("stackBefore", units);
            b.put("slotBefore", before);
            b.save("depositing");
            pgc_quests.addRelicToQuestBuilder(player, relic, false);
        }
        int units = b.count("stackBefore");
        long before = b.number("slotBefore");
        long after = getCollectionSlotValue(player, b.value("slot"));
        boolean consumed = units == 1 ? !exists(relic) || relic.isBeingDestroyed() :
            here(relic) && getCount(relic) == units - 1 && same(utils.getContainingPlayer(relic), player);
        need(consumed && after == Math.max(1L, before) + 1,
            "Inspect the original stack and collection point before another deposit.");
        b.put("slotAfter", after);
        return b.save("deposited");
    }

    public static Receipt migrateRelic(String id, obj_id player, long revision, String migration) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M271");
        return new Book(rule, player).migrate(revision, migration);
    }

    /** The first collection point belongs to the native Chronicle collection.
     * A single player-side reservation protects the last expendable use. */
    public static Receipt reserveRelic(String id, obj_id player, String draft, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M271");
        Book b = new Book(rule, player);
        b.issuance();
        actor(player);
        b.expect(revision);
        label(draft);
        if (b.is("reserved") && now() >= b.number("expires")) b.save("released");
        if (b.is("reserved") && draft.equals(b.value("draft"))) return b.receipt();
        b.phase("empty", "deposited", "published", "released");
        int spent = b.has("spent") ? b.count("spent") : 0;
        need(spent < 128, "The operator must archive this settled register under a reviewed successor approval.");
        b.unspentDraft(draft);
        String slot = b.terms.value("slot");
        need(getCollectionSlotValue(player, slot) > 1, "Deposit a relic through the native quest builder first.");
        b.put("slot", slot);
        b.put("draft", draft);
        b.put("expires", now() + b.terms.num("duration"));
        return b.save("reserved");
    }

    public static Receipt discardRelic(String id, obj_id player, String draft, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M271");
        Book b = new Book(rule, player);
        if (b.is("released")) return b.receipt();
        b.phase("reserved");
        b.expect(revision);
        need(b.value("draft").equals(draft), "The slot belongs to another draft.");
        if (now() < b.number("expires")) actor(player);
        return b.save("released");
    }

    /** Charge this slot here in place of the ordinary builder decrement.
     * Only an exact matching draft and reservation can spend its use. */
    public static Receipt publishRelic(String id, obj_id player, String draft, long reservation)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M271");
        Book b = new Book(rule, player);
        need(b.value("draft").equals(draft), "Return to the original draft.");
        if (b.is("published") && b.number("reservation") == reservation) return b.receipt();
        String slot = b.value("slot");
        if (b.is("reserved"))
        {
            b.issuance();
            actor(player);
            b.expect(reservation);
            if (now() >= b.number("expires")) return b.save("released");
            long value = getCollectionSlotValue(player, slot);
            need(value > 1, "The first collection point cannot be spent.");
            b.put("before", value);
            b.put("reservation", reservation);
            b.save("publishing");
            need(modifyCollectionSlotValue(player, slot, -1), "Inspect the unconfirmed native collection debit.");
        }
        b.phase("publishing");
        need(b.number("reservation") == reservation && getCollectionSlotValue(player, slot) == b.number("before") - 1,
            "Verify the one outstanding slot debit before publication.");
        int spent = b.has("spent") ? b.count("spent") : 0;
        b.put("used." + spent, draft);
        b.put("spent", spent + 1);
        return b.save("published");
    }


    private static int componentCount(Book b, obj_id item, boolean metal)
    {
        local(item);
        if (!metal)
        {
            matchingTemplate(item, b.terms.value("support"));
            return Math.max(1, getCount(item));
        }
        need(same(b.terms.object("metal"), getResourceContainerResourceType(item)), "Choose the approved metal resource.");
        return getResourceContainerQuantity(item);
    }

    /** The project owns a single commissioned arch already staged out of
     * public reach. Only the completed receipt can release it for display.
     * No deposit may double as the finished object. */
    public static Receipt contribute(String id, obj_id project, obj_id builder, obj_id item, boolean metal,
        int agreed, obj_id arch, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M164");
        Book b = new Book(rule, project);
        b.issuance();
        if (!b.is("receiving"))
        {
            b.phase("empty", "collecting");
            b.expect(revision);
            withinReach(builder, project);
            tradeable(item);
            obj_id bag = directInventory(builder, item);
            stock(arch, project, b.terms.value("arch"));
            if (b.is("empty"))
            {
                b.put("arch", arch);
                b.put("metal", 0);
                b.put("parts", 0);
                b.put("entries", 0);
            }
            int total = b.count("entries");
            String key = metal ? "metal" : "parts";
            need(total < 32 && b.owns("arch", arch) && !same(arch, item) && agreed > 0 &&
                agreed == componentCount(b, item, metal) &&
                agreed <= b.terms.num(metal ? "units" : "pieces") - b.count(key),
                "Confirm a complete stack within the unfilled project amount.");
            for (int i = 0; i < total; i++) need(!b.owns("item." + i, item), "Already deposited.");
            spaceFor(item, project);
            b.put("deposit", item);
            b.put("builder", builder);
            b.put("bag", bag);
            b.put("agreed", agreed);
            b.put("material", key);
            b.save("receiving");
        }
        need(b.owns("deposit", item) && b.owns("builder", builder) && b.count("agreed") == agreed &&
            b.owns("arch", arch) && ("metal".equals(b.value("material")) == metal), "Finish the recorded deposit first.");
        if (!same(project, getContainedBy(item))) directInventory(builder, item);
        need(componentCount(b, item, metal) == agreed, "The offered quantity changed.");
        b.move("receive", item, b.object("bag"), project);
        return finishDeposit(b);
    }

    private static Receipt finishDeposit(Book b)
    {
        int i = b.count("entries"), quantity = b.count("agreed");
        String kind = b.value("material");
        b.put("item." + i, b.object("deposit"));
        b.put("donor." + i, b.object("builder"));
        b.put("amount." + i, quantity);
        b.put("kind." + i, kind);
        b.put(kind, b.count(kind) + quantity);
        b.put("entries", i + 1);
        b.drop("deposit", "builder", "bag", "agreed", "material", "moved.receive", "move", "route");
        if (b.count("metal") != b.terms.num("units") || b.count("parts") != b.terms.num("pieces"))
            return b.save("collecting");
        stock(b.object("arch"), b.host, b.terms.value("arch"));
        for (int j = 0; j <= i; ++j)
        {
            obj_id item = b.object("item." + j);
            need(same(b.host, getContainedBy(item)) &&
                componentCount(b, item, "metal".equals(b.value("kind." + j))) == b.count("amount." + j),
                "Restore every recorded deposit before releasing the arch.");
        }
        return b.save("complete");
    }

    public static Receipt cancelArch(String id, obj_id project, obj_id owner, long revision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M164");
        Book b = new Book(rule, project);
        if (b.is("complete") || b.is("cancelled")) return b.receipt();
        b.expect(revision);
        withinReach(owner, project);
        need(same(getOwner(project), owner), "Only the project owner may cancel.");
        b.phase("collecting", "receiving");
        if (b.is("receiving"))
        {
            obj_id item = b.object("deposit");
            local(item);
            if (same(project, getContainedBy(item)))
            {
                b.issuance();
                finishDeposit(b);
                if (b.is("complete")) return b.receipt();
            }
            else
            {
                need(b.owns("bag", getContainedBy(item)), "Reconcile the last pending deposit first.");
                b.drop("deposit", "builder", "bag", "agreed", "material", "move", "route");
            }
        }
        return b.save("cancelled");
    }

    public static Receipt recoverDeposit(String id, obj_id project, obj_id builder, int index) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M164");
        Book b = new Book(rule, project);
        b.phase("cancelled");
        need(index >= 0 && index < b.count("entries") && b.owns("donor." + index, builder),
            "Only the registered contributor may collect this deposit.");
        if (b.has("moved.refund" + index)) return b.receipt();
        withinReach(builder, project);
        obj_id item = b.object("item." + index);
        local(item);
        int count = "metal".equals(b.value("kind." + index)) ? getResourceContainerQuantity(item) : Math.max(1, getCount(item));
        need(count == b.count("amount." + index), "Restore the original quantity before collection.");
        b.move("refund" + index, item, project, inventory(builder));
        return b.receipt();
    }

    public static obj_id finishedArch(String id, obj_id project) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M164");
        Book b = new Book(rule, project);
        if (!b.is("complete")) return null;
        obj_id arch = b.object("arch");
        need(here(arch) && same(project, getContainedBy(arch)), "Locate the registered arch for display.");
        return arch;
    }
}
