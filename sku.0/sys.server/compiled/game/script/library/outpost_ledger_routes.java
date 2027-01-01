package script.library;

import script.obj_id;
import script.library.outpost_release.Entry;

/** One relay authority or one bank-enabled, dedicated through-seat allotment. */
public final class outpost_ledger_routes extends outpost_ledger
{
    private static void rider(Book b, obj_id player)
    {
        withinReach(player, b.host);
        need(b.count("guild") > 0 && getGuildId(player) == b.count("guild"), "Use a current rider in this guild.");
        stock(b.object("baton"), b.host, b.value("template"));
    }

    /** The physical transponder stays in the station. Its race authority travels with the leg. */
    public static Receipt startRelay(String id, obj_id station, obj_id player, obj_id transponder) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M408");
        Book b = new Book(rule, station);
        b.issuance();
        b.phase("empty", "depositing");
        withinReach(player, station);
        matchingTemplate(station, b.terms.value("station"));
        if (b.is("empty"))
        {
            int guild = getGuildId(player);
            need(guild > 0, "Enter with a guild rider.");
            obj_id bag = directInventory(player, transponder);
            stock(transponder, bag, b.terms.value("baton"));
            tradeable(transponder);
            spaceFor(transponder, station);
            b.put("guild", guild);
            b.put("legs", b.terms.num("legs"));
            b.put("baton", transponder);
            b.put("template", b.terms.value("baton"));
            b.put("owner", player);
            b.put("bag", bag);
            b.save("depositing");
        }
        need(b.owns("owner", player) && b.owns("baton", transponder), "Finish the original transponder deposit.");
        b.move("baton", transponder, b.object("bag"), station);
        rider(b, player);
        b.put("holder", player);
        b.put("leg", 1);
        return b.save("racing");
    }

    public static boolean holdsRelay(String id, obj_id station, obj_id player, obj_id transponder, int leg) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M408");
        Book b = new Book(rule, station);
        return b.current() && b.is("racing") && b.owns("holder", player) && b.owns("baton", transponder) &&
            b.count("leg") == leg && here(transponder) && same(getContainedBy(transponder), station) &&
            here(player) && getGuildId(player) == b.count("guild");
    }

    /** Called only by the contest's confirmed leg-finish handler at the station. */
    public static Receipt completeLeg(String id, obj_id station, obj_id player, obj_id transponder,
                                      int leg, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M408");
        Book b = new Book(rule, station);
        b.issuance();
        b.expect(revision);
        b.phase("racing");
        rider(b, player);
        need(b.owns("holder", player) && b.owns("baton", transponder) && leg == b.count("leg"),
            "Only the current holder may finish this leg.");
        b.put("finished", leg);
        return b.save(leg == b.count("legs") ? "finished" : "handoff");
    }

    public static Receipt passRelay(String id, obj_id station, obj_id outgoing, obj_id incoming,
                                    obj_id transponder, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M408");
        Book b = new Book(rule, station);
        b.issuance();
        b.expect(revision);
        b.phase("handoff");
        need(b.owns("holder", outgoing) && b.owns("baton", transponder) && !same(outgoing, incoming),
            "Confirm the same holder and a different teammate.");
        rider(b, outgoing);
        rider(b, incoming);
        b.put("holder", incoming);
        b.put("leg", b.count("leg") + 1);
        return b.save("racing");
    }

    public static Receipt inspectRelay(String id, obj_id station) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M408");
        return new Book(rule, station).receipt();
    }

    /** Contest withdrawal is a server event. A withdrawn entry cannot be advanced again. */
    public static Receipt closeRelay(String id, obj_id station, long revision, boolean withdrawn) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M408");
        Book b = new Book(rule, station);
        b.expect(revision);
        if (b.is("closed")) return b.receipt();
        b.phase("depositing", "racing", "handoff", "finished", "returning");
        if (!b.is("returning"))
        {
            need(b.is("finished") || withdrawn, "Finish or withdraw from the contest first.");
            if (b.is("depositing"))
            {
                obj_id baton = b.object("baton");
                local(baton);
                if (same(getContainedBy(baton), b.object("bag")) && !b.has("moved.baton"))
                {
                    b.drop("move", "route");
                    return b.save("closed");
                }
                b.move("baton", baton, b.object("bag"), station);
            }
            b.save("returning");
        }
        obj_id owner = b.object("owner");
        withinReach(owner, station);
        b.move("return", b.object("baton"), station, inventory(owner));
        return b.save("closed");
    }

    private static void seat(Book b, int leg)
    {
        obj_id token = b.object("seat" + leg);
        requirePeer(b.entry, token);
        need(same(getContainedBy(token), b.host) && !isInSecureTrade(token),
            "The operator must restore the original seat allotment.");
    }

    /** One signed set of physical seat tokens, held only in this register. */
    public static Receipt buyPassage(String id, obj_id desk, obj_id passenger) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M468");
        Book b = new Book(rule, desk);
        b.issuance();
        b.phase("empty");
        peaceful(passenger);
        withinReach(passenger, desk);
        String[] ports = b.terms.list("ports"), fares = b.terms.list("fares"), seats = b.terms.list("seats");
        int total = 0;
        for (int i = 0; i < ports.length; ++i) b.put("port" + i, ref(ports[i]));
        requirePeer(rule, b.object("port0"));
        withinReach(passenger, b.object("port0"));
        for (int i = 0; i < seats.length; ++i)
        {
            b.put("seat" + i, ref(seats[i]));
            b.put("fare" + i, fares[i]);
            seat(b, i);
            total += Integer.parseInt(fares[i]);
        }
        need(hasScript(desk, "outpost.ledger.account") && getBankBalance(passenger) >= total,
            "Check the ticket office and the total banked fare.");
        b.put("total", total);
        b.put("remaining", total);
        b.put("passenger", passenger);
        b.put("legs", seats.length);
        b.put("completed", 0);
        b.put("at", b.object("port0"));
        b.save("charging");
        b.pay("fare", passenger, desk, total);
        return b.receipt();
    }

    private static Receipt reconcile(Book b) throws InterruptedException
    {
        if (b.pending()) return b.receipt();
        if (b.is("charging"))
        {
            if (!b.has("paid.fare")) return b.save("void");
            if (!b.has("withdrawn") && b.current()) return b.save("ticketed");
            b.save("refunding");
        }
        if (b.is("refunding") && b.pay("refund", b.host, b.object("passenger"), b.count("remaining")))
        {
            b.put("refunded", b.count("remaining"));
            b.put("remaining", 0);
            return b.save("cancelled");
        }
        return b.receipt();
    }

    public static Receipt refreshPassage(String id, obj_id desk) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M468");
        return reconcile(new Book(rule, desk));
    }

    /** Use from the trusted boarding handler after checking the passenger at this departure point. */
    public static Receipt boardFlight(String id, obj_id desk, obj_id passenger, obj_id port, obj_id token,
                                      long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M468");
        Book b = new Book(rule, desk);
        b.issuance();
        b.expect(revision);
        b.phase("ticketed");
        int leg = b.count("completed");
        need(b.owns("passenger", passenger) && b.owns("at", port) && b.owns("port" + leg, port) &&
            b.owns("seat" + leg, token), "Use the confirmed passenger, departure and seat.");
        seat(b, leg);
        b.put("boarding", b.version + 1);
        return b.save("inTransit");
    }

    /** Confirmed arrival or a confirmed refusal at origin. A timeout is neither. */
    public static Receipt resolveFlight(String id, obj_id desk, obj_id passenger, long boarding,
                                        obj_id confirmedPort, boolean arrived) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M468");
        Book b = new Book(rule, desk);
        b.phase("inTransit");
        need(b.owns("passenger", passenger) && b.number("boarding") == boarding,
            "Recover the original boarding receipt.");
        int leg = b.count("completed");
        need(b.owns("port" + (arrived ? leg + 1 : leg), confirmedPort), "Confirm the expected arrival or original departure.");
        b.drop("boarding");
        if (arrived)
        {
            b.put("at", confirmedPort);
            b.put("completed", leg + 1);
            b.put("remaining", b.count("remaining") - b.count("fare" + leg));
            if (leg + 1 == b.count("legs")) return b.save("arrived");
        }
        if (!b.has("withdrawn") && b.current()) return b.save("ticketed");
        b.save("refunding");
        return reconcile(b);
    }

    /** Cancel at the passenger's request or on a confirmed route withdrawal. */
    public static Receipt cancelPassage(String id, obj_id desk, obj_id passenger, long revision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M468");
        Book b = new Book(rule, desk);
        need(b.owns("passenger", passenger), "Use the original ticket.");
        if (b.is("cancelled") || b.is("void") || b.is("arrived") || b.is("refunding")) return reconcile(b);
        b.expect(revision);
        b.phase("charging", "ticketed", "inTransit");
        b.put("withdrawn", b.count("completed"));
        b.save(b.is("ticketed") ? "refunding" : b.state);
        return reconcile(b);
    }

    public static boolean holdsSeat(String id, obj_id desk, obj_id token) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M468");
        Book b = new Book(rule, desk);
        if (!b.is("charging") && !b.is("ticketed") && !b.is("inTransit")) return false;
        int next = b.count("completed");
        if (b.has("withdrawn")) return b.is("inTransit") && b.owns("seat" + next, token);
        for (int i = next; i < b.count("legs"); ++i)
            if (b.owns("seat" + i, token)) return true;
        return false;
    }
}
