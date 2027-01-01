package script.library;

import script.obj_id;
import script.library.outpost_release.Entry;

/**
 * Re-open the original authority's receipt after a disconnect or a stale
 * revision. No payment, collection, timeout or access decision is advanced.
 * Only trusted handlers may see the full facts. Filter them before display.
 */
public final class outpost_ledger_receipts extends outpost_ledger
{
    private outpost_ledger_receipts() {}

    public static Receipt printRun(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M005");
        return new Book(rule, host).receipt();
    }

    public static Receipt stage(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M017");
        return new Book(rule, host).receipt();
    }

    public static Receipt pilotPack(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M033");
        return new Book(rule, host).receipt();
    }

    public static Receipt invitation(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M035");
        return new Book(rule, host).receipt();
    }

    public static Receipt museumSlot(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M036");
        return new Book(rule, host).receipt();
    }

    public static Receipt exhibit(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M040");
        return new Book(rule, host).receipt();
    }

    public static Receipt costume(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M062");
        return new Book(rule, host).receipt();
    }

    public static Receipt robeLoan(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M064");
        return new Book(rule, host).receipt();
    }

    public static Receipt spear(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M072");
        return new Book(rule, host).receipt();
    }

    public static Receipt sensorSelection(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M087");
        return new Book(rule, host).receipt();
    }

    public static Receipt milkLot(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M098");
        return new Book(rule, host).receipt();
    }

    public static Receipt forceChannel(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M124");
        return new Book(rule, host).receipt();
    }

    public static Receipt lineage(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M134");
        return new Book(rule, host).receipt();
    }

    public static Receipt arch(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M164");
        return new Book(rule, host).receipt();
    }

    public static Receipt auction(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M187");
        return new Book(rule, host).receipt();
    }

    public static Receipt steelOrder(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M188");
        return new Book(rule, host).receipt();
    }

    public static Receipt barter(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M190");
        return new Book(rule, host).receipt();
    }

    public static Receipt remittance(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M198");
        return new Book(rule, host).receipt();
    }

    public static Receipt suite(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M204");
        return new Book(rule, host).receipt();
    }

    public static Receipt relic(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M271");
        return new Book(rule, host).receipt();
    }

    public static Receipt questDeposit(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M272");
        return new Book(rule, host).receipt();
    }

    public static Receipt freight(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M404");
        return new Book(rule, host).receipt();
    }

    public static Receipt ticket(String id, obj_id host) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M468");
        return new Book(rule, host).receipt();
    }

    public static Receipt archivedSuite(String id, obj_id locker, int approvalRevision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M204");
        return new Book(rule, locker).archived(approvalRevision);
    }

    public static Receipt archivedFreight(String id, obj_id hold, int approvalRevision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M404");
        return new Book(rule, hold).archived(approvalRevision);
    }

    public static Receipt archivedRelic(String id, obj_id player, int approvalRevision) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M271");
        return new Book(rule, player).archived(approvalRevision);
    }
}
