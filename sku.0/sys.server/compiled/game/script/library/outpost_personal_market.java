package script.library;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import script.obj_id;
import script.library.outpost_personal_bazaar.Query;
import script.library.outpost_release.Entry;

/** Consistent comparisons over an authorized native market snapshot. No new auction authority. */
public final class outpost_personal_market extends outpost_personal
{
    private static final Pattern VALUE = Pattern.compile("[a-zA-Z0-9]([a-zA-Z0-9 ._/-]*[a-zA-Z0-9])?");

    private outpost_personal_market() {}

    /**
     * One active immediate offer visible to the buyer. The market owner
     * supplies the real stack quantity, a revision that changes on relisting
     * or relocation and GetBuyNowPriceWithSalesTax() as the payable total.
     * Item volume, display names and timed bids cannot supply these terms.
     */
    public static final class Lot
    {
        public final long listing, revision;
        public final int quantity, total;
        public final String unitPrice, priceLabel;
        public final Map<String,String> properties;

        public Lot(long listing, long revision, int quantity, int total, Map<String,String> properties)
        {
            ensure(listing > 0 && revision > 0 && quantity > 0 && total > 0 &&
                properties != null && properties.size() <= 32, "Invalid native listing");
            this.listing = listing;
            this.revision = revision;
            this.quantity = quantity;
            // Show the exact ratio and the amount the market actually charges.
            // A rounded decimal can put two different prices on the same screen.
            int whole = total / quantity, numerator = total % quantity;
            int divisor = quantity;
            for (int r = numerator; r != 0; )
            {
                int remainder = divisor % r;
                divisor = r;
                r = remainder;
            }
            this.unitPrice = numerator == 0 ? Integer.toString(whole) :
                (whole == 0 ? "" : whole + " ") + (numerator / divisor) + "/" + (quantity / divisor);
            this.priceLabel = unitPrice + (quantity == total ? " credit" : " credits") + " each   |   " +
                quantity + (quantity == 1 ? " unit" : " units") + "   |   " +
                total + (total == 1 ? " credit" : " credits") + " total";
            this.total = total;
            this.properties = Collections.unmodifiableMap(new TreeMap<>(properties));
        }
    }

    private static final class Screen
    {
        final Query query;
        final Map<String,String> filter;
        final long epoch;
        final List<Lot> items;
        final int count, inventorySize;

        Screen(Entry rule, obj_id buyer, Query request, Map<String,String> filters, long epoch, List<Lot> visible)
            throws InterruptedException
        {
            query = outpost_personal_bazaar.currentQuery(rule.id, buyer);
            ensure(query.matches(request), "The original bazaar search is no longer active");
            Terms policy = new Terms(rule);
            this.count = policy.number("pageSize");
            ensure(epoch > 0 && visible != null && visible.size() <= 4096 && filters != null &&
                filters.size() <= 32, "Request a bounded market snapshot");
            this.epoch = epoch;
            this.inventorySize = visible.size();
            Set<String> allowed = new HashSet<>();
            Collections.addAll(allowed, policy.string("properties").split(","));
            approved(filters, allowed);
            this.filter = Collections.unmodifiableMap(new TreeMap<>(filters));
            this.items = new ArrayList<>();
            Set<Long> seen = new HashSet<>();
            for (Lot row : visible)
            {
                ensure(row != null && seen.add(row.listing), "Duplicate listing in the native snapshot");
                approved(row.properties, allowed);
                if (row.properties.entrySet().containsAll(filter.entrySet())) items.add(row);
            }
            ensure(seen.size() == inventorySize, "Refresh the entire bazaar inventory");
            // Positive int quantities and totals fit exact cross-products in a long.
            items.sort((a,b) -> {
                int price = Long.compare((long)a.total*b.quantity, (long)b.total*a.quantity);
                return price != 0 ? price : Long.compare(a.listing, b.listing);
            });
        }

        private static void approved(Map<String,String> input, Set<String> names)
        {
            for (Map.Entry<String,String> pair : input.entrySet())
            {
                String value = pair.getValue();
                ensure(names.contains(pair.getKey()) && value != null && value.length() <= 96 &&
                    VALUE.matcher(value).matches(), "Use only approved market columns and values");
            }
        }

        boolean matches(Screen newer)
        {
            if (!query.matches(newer.query) || inventorySize != newer.inventorySize ||
                !filter.equals(newer.filter) || epoch != newer.epoch || items.size() != newer.items.size()) return false;
            for (int i=0; i<items.size(); ++i)
            {
                Lot a = items.get(i), b = newer.items.get(i);
                if (a.listing != b.listing || a.revision != b.revision || a.total != b.total ||
                    a.quantity != b.quantity || !a.properties.equals(b.properties)) return false;
            }
            return true;
        }
    }

    public static final class Page
    {
        public final int start, total;
        public final boolean refreshed, more;
        public final List<Lot> lots;
        private final Screen snapshot;
        private boolean used;

        private Page(Screen s, int offset, boolean reset)
        {
            start = offset;
            total = s.items.size();
            snapshot = s;
            refreshed = reset;
            int end = Math.min(start + s.count, total);
            lots = Collections.unmodifiableList(new ArrayList<>(s.items.subList(start, end)));
            more = end < total;
        }
    }

    /**
     * Retain the query at dispatch. The trusted service must supply the
     * complete, coherent buyer-visible result before native offset paging,
     * with a new epoch when inventory or visibility changes. Reject partial
     * results at the source. A null cursor opens the first page.
     */
    public static Page compareListings(String id, obj_id buyer, Query query, Map<String,String> filters,
        long nativeEpoch, List<Lot> visible, Page cursor) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M186");
        Screen current = new Screen(rule, buyer, query, filters, nativeEpoch, visible);
        if (cursor == null) return new Page(current, 0, false);
        ensure(cursor.snapshot.query.buyer.equals(buyer), "This comparison belongs to another buyer");
        synchronized (cursor)
        {
            if (cursor.used || !current.matches(cursor.snapshot))
            {
                cursor.used = true;
                return new Page(current, 0, true);
            }
            ensure(cursor.more, "End of comparison");
            cursor.used = true;
            return new Page(current, cursor.start + cursor.lots.size(), false);
        }
    }

    /**
     * One price review only. The native owner must still conditionally
     * validate the exact generation, visibility, listing revision, quantity
     * and payable total before any debit. This method cannot purchase.
     */
    public static Lot reprice(String id, obj_id buyer, Page accepted, long listing, long revision, int acceptedTotal,
        long nativeEpoch, List<Lot> current) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M186");
        ensure(accepted != null && accepted.snapshot.query.buyer.equals(buyer), "Open the listing before buying");
        synchronized (accepted)
        {
            ensure(!accepted.used, "Refresh the comparison before starting another purchase");
            accepted.used = true;
            Screen live = new Screen(rule, buyer, accepted.snapshot.query, accepted.snapshot.filter, nativeEpoch, current);
            ensure(live.matches(accepted.snapshot), "The market changed. Refresh and approve the new terms");
            for (Lot candidate : accepted.lots)
                if (candidate.listing == listing && candidate.revision == revision && candidate.total == acceptedTotal)
                {
                    return candidate;
                }
        }
        throw new IllegalArgumentException("Approve a visible listing and its exact total");
    }
}
