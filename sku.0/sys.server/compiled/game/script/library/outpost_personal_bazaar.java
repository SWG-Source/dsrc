package script.library;

import java.util.Arrays;
import script.obj_id;
import script.library.outpost_release.Entry;

/**
 * Buyer-side lifetime of one native bazaar request. CommoditiesMarket.cpp
 * fires TRIG_QUERY_AUCTIONS on the character before dispatch, with the
 * buyer and container only. No results or purchase rights are implied.
 */
public abstract class outpost_personal_bazaar extends outpost_personal
{
    private static final String SELECTOR = "outpost.personalBazaar";
    private static final String ACTIVE = "outpost.bazaar.query";
    private static long sequence;

    // Two requests at one terminal can share a clock tick. The owner keeps
    // a Query object in this VM. The serial never comes from the client.
    private static synchronized String nextRequest()
    {
        sequence = Math.incrementExact(sequence);
        return Long.toString(sequence);
    }

    public static final class Query
    {
        public final obj_id buyer, terminal;
        private final String[] receipt;

        private Query(obj_id buyer, obj_id terminal, String[] receipt)
        {
            this.buyer = buyer;
            this.terminal = terminal;
            this.receipt = receipt.clone();
        }

        boolean matches(Query other)
        {
            return other != null && Arrays.equals(receipt, other.receipt);
        }
    }

    protected static void forgetQuery(obj_id self) throws InterruptedException
    {
        if (sameId(getSelf(), self) && utils.hasScriptVar(self, ACTIVE))
            ensure(utils.removeScriptVar(self, ACTIVE), "Discard the previous bazaar request");
    }

    private static void terminalAccess(Entry rule, obj_id buyer, obj_id terminal) throws InterruptedException
    {
        personal(rule, buyer);
        ensure(hasScript(buyer, "outpost.personal.bazaar") && hasObjVar(buyer, SELECTOR) &&
            rule.id.equals(getStringObjVar(buyer, SELECTOR)) && isCommoditiesServerAvailable() &&
            liveObject(terminal) && isInWorld(terminal) && getGameObjectType(terminal) == GOT_terminal_bazaar &&
            sameCell(getLocation(buyer), getLocation(terminal)) && canSee(buyer, terminal),
            "Open a search at a live bazaar terminal");
        float distance = getDistance(buyer, terminal);
        ensure(distance >= 0 && distance <= travel.MAXIMUM_TERMINAL_DISTANCE, "Return to the same bazaar terminal");
    }

    protected static void nativeQuery(obj_id self, obj_id buyer, obj_id terminal) throws InterruptedException
    {
        // A vendor request or withdrawn pin must also invalidate old pages.
        forgetQuery(self);
        if (!sameId(self, buyer) || !hasObjVar(self, SELECTOR)) return;
        Entry rule = outpost_extension.require(getStringObjVar(self, SELECTOR), "M186");
        terminalAccess(rule, buyer, terminal);
        String[] receipt = {rule.id, rule.fingerprint, outpost_release.release(),
            oid(buyer), oid(terminal), nextRequest()};
        ensure(utils.setScriptVar(buyer, ACTIVE, receipt) &&
            Arrays.equals(receipt, utils.getStringArrayScriptVar(buyer, ACTIVE)), "Repeat the bazaar search");
    }

    /**
     * Retain this receipt on the buyer authority at dispatch, tied to the
     * actual native request ID. Never obtain a fresh receipt to associate
     * a delayed reply. Stock headers do not supply a complete inventory.
     */
    public static Query currentQuery(String id, obj_id buyer) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M186");
        outpost_extension.authorize(rule, buyer);
        ensure(utils.hasScriptVar(buyer, ACTIVE), "Open a new bazaar search");
        String[] data = utils.getStringArrayScriptVar(buyer, ACTIVE);
        ensure(data != null && data.length == 6 && rule.id.equals(data[0]) && rule.fingerprint.equals(data[1]) &&
            outpost_release.release().equals(data[2]) && oid(buyer).equals(data[3]) && exactLong(data[5]) > 0,
            "The bazaar search has changed");
        obj_id terminal = obj_id.getObjId(exactLong(data[4]));
        terminalAccess(rule, buyer, terminal);
        return new Query(buyer, terminal, data);
    }
}
