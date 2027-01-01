package script.library;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import script.dictionary;
import script.obj_id;
import script.library.outpost_release.Entry;

/**
 * One journal on the persistent authority for a sale, item, player or facility.
 * Calls are synchronous on that object's game script. No distributed lock or
 * database durability is implied by an objvar write. A script must keep stock
 * transfers out of a dedicated vault while a claim is outstanding.
 */
public abstract class outpost_ledger extends outpost_items_support
{
    /** Trusted host result. Send only the requesting player's own fields to UI. */
    public static final class Receipt
    {
        public final String entry;
        public final obj_id host;
        public final String pin;
        public final int approvalRevision;
        public final long revision;
        public final String state;
        public final boolean waitingForBank;
        public final Map<String,String> facts;

        private Receipt(Book b)
        {
            this(b.host, b.identity, b.version, b.state, b.rows);
        }

        private Receipt(obj_id owner, String[] identity, long version, String phase, Map<String,String> fields)
        {
            entry = identity[4];
            host = owner;
            pin = identity[8];
            approvalRevision = Integer.parseInt(identity[7]);
            revision = version;
            state = phase;
            waitingForBank = fields.containsKey("bank.tag");
            facts = Collections.unmodifiableMap(new TreeMap<>(fields));
        }
    }

    static void need(boolean ok, String message)
    {
        if (!ok)
            throw new IllegalArgumentException(message);
    }

    static String code(obj_id id)
    {
        need(isIdValid(id) && id.getValue() > 0, "A stable network identity is required.");
        return Long.toString(id.getValue());
    }

    static obj_id ref(String text)
    {
        long value = Long.parseLong(text);
        need(value > 0, "Invalid recorded network identity.");
        return obj_id.getObjId(value);
    }

    static void local(obj_id id)
    {
        need(here(id) && isObjectPersisted(id), "Load the original persistent object on its authority.");
    }

    // A participant is checked in addition to, never instead of, the
    // receiving script's outpost_extension.authorize guard. It is not self.
    static boolean peer(Entry entry, obj_id participant)
    {
        String key = "outpost.extensions." + entry.value("scope");
        return here(participant) && isObjectPersisted(participant) &&
            entry.id.equals(binding(participant, key + ".entry")) &&
            entry.fingerprint.equals(binding(participant, key + ".pin"));
    }

    static void requirePeer(Entry entry, obj_id participant)
    {
        need(peer(entry, participant), "This fixture is not pinned to the same server operation.");
    }

    static long now()
    {
        int seconds = getCalendarTime();
        need(seconds > 0, "The galaxy clock is unavailable.");
        return seconds;
    }

    static String label(String token)
    {
        need(token != null && token.matches("[a-zA-Z0-9][a-zA-Z0-9_.-]{0,95}"), "Choose a server record identifier.");
        return token;
    }

    static int cost(int units, int price)
    {
        need(units > 0 && price > 0 && (long)units * price <= Integer.MAX_VALUE, "Invalid quantity or total price.");
        return units * price;
    }

    static obj_id inventory(obj_id player) throws InterruptedException
    {
        actor(player);
        obj_id bag = utils.getInventoryContainer(player);
        need(here(bag) && same(player, getContainedBy(bag)), "The original inventory must be available.");
        return bag;
    }

    static void stock(obj_id item, obj_id container, String template)
    {
        local(item);
        need(same(container, getContainedBy(item)) && !isInSecureTrade(item) &&
            template.equals(getTemplateName(item)), "The designated item, template or holder has changed.");
    }

    static void tradeable(obj_id item) throws InterruptedException
    {
        local(item);
        need(canTrade(item) && !isInSecureTrade(item) && !isNoTradeShared(item) &&
            !utils.isItemNoDrop(item) && !isIdValid(getBioLink(item)), "This item cannot change hands.");
    }

    static void spaceFor(obj_id item, obj_id container)
    {
        need(here(container) && canPutIn(item, container) == CEC_SUCCESS,
            "Make room for the original item in its destination.");
    }

    /**
     * Read and write one flat array. Preserve the compare token across native
     * calls, including calls which can re-enter a server handler synchronously.
     */
    static final class Book
    {
        // Limit both retained host data and past-publication scans. Never
        // evict an older receipt when the final archive page is occupied.
        private static final int MAX_ARCHIVES = 16;
        final Entry entry;
        final obj_id host;
        final outpost_ledger_terms terms;
        final String key;
        final Map<String,String> rows = new TreeMap<>();
        String state = "empty";
        long version;
        private String[] before;
        private final String[] identity;
        private boolean current;

        Book(Entry entry, obj_id owner) throws InterruptedException
        {
            this.entry = entry;
            host = owner;
            need(same(getSelf(), host), "Run the operation on its registered authority.");
            local(host);
            outpost_extension.authorize(entry, host);
            Entry binding = outpost_extension.binding(entry);
            terms = new outpost_ledger_terms(entry);
            String scope = entry.value("scope");
            key = "outpost.ledger." + scope;
            String[] stamp = {"ledger1", outpost_release.galaxy(), code(host), scope, entry.id,
                entry.value("feature"), binding.id, entry.value("revision"), entry.fingerprint,
                binding.fingerprint, entry.value("configurationSha256")};
            before = read();
            if (before == null)
            {
                identity = stamp;
                current = true;
                return;
            }
            need(before.length >= stamp.length + 2 && before.length <= 512, "Inspect the original operation receipt.");
            identity = Arrays.copyOf(before, stamp.length);
            for (int i = 0; i < 7; ++i)
                need(stamp[i].equals(identity[i]), "The operation belongs to a different owner or release binding.");
            current = Arrays.equals(stamp, identity);
            version = Long.parseLong(before[stamp.length]);
            state = before[stamp.length + 1];
            need(version > 0 && state != null && !state.isEmpty(), "Invalid ledger phase.");
            for (int i = stamp.length + 2; i < before.length; ++i)
            {
                String line = before[i];
                int at = line == null ? -1 : line.indexOf('=');
                need(at > 0 && at + 1 < line.length() && rows.put(line.substring(0, at), line.substring(at + 1)) == null,
                    "An incomplete server receipt requires reconciliation.");
            }
        }

        String[] read()
        {
            if (!hasObjVar(host, key)) return null;
            String[] data = getStringArrayObjVar(host, key);
            need(data != null, "The ledger contains an unexpected field type.");
            return data;
        }

        void issuance()
        {
            need(current, "Settle the original obligation and apply its reviewed migration before new work.");
        }

        private String archiveKey(int epoch)
        {
            need(epoch > 0, "Invalid prior approval revision.");
            return "outpost.ledgerLog." + identity[3] + ".r" + epoch;
        }

        private int historyDepth()
        {
            int depth = has("history.count") ? count("history.count") : 0;
            need(depth >= 0 && depth <= MAX_ARCHIVES && depth < Integer.parseInt(identity[7]),
                "Reconcile the approval history before continuing.");
            return depth;
        }

        // Read only a preceding revision linked by the newer journal. Check
        // the exact host, binding, approval pin and monotonic receipt number.
        private Receipt previous(Receipt newer, int depth)
        {
            int epoch = newer.approvalRevision - 1;
            String archive = archiveKey(epoch);
            need(depth >= 1 && depth <= MAX_ARCHIVES && Integer.toString(depth).equals(newer.facts.get("history.count")) &&
                hasObjVar(host, archive), "A registered archive is unavailable.");
            String[] data = getStringArrayObjVar(host, archive);
            int n = identity.length;
            need(data != null && data.length >= n + 2 && data.length <= 512 &&
                Integer.toString(epoch).equals(data[7]) && data[8] != null && data[8].equals(newer.facts.get("history.pin")) &&
                data[n] != null && data[n].equals(newer.facts.get("history.version")) &&
                data[n+1] != null && !data[n+1].isEmpty(), "The archived receipt does not match this approval.");
            for (int i = 0; i < 7; ++i)
                need(identity[i].equals(data[i]), "A different authority owns this archived receipt.");
            long priorVersion = Long.parseLong(data[n]);
            need(priorVersion > 0 && priorVersion < newer.revision, "Inspect the archived receipt order.");
            Map<String,String> fields = new TreeMap<>();
            int size = 0;
            for (int i = n + 2; i < data.length; ++i)
            {
                int at = data[i] == null ? -1 : data[i].indexOf('=');
                need(at > 0 && at + 1 < data[i].length() && (size += data[i].length()) <= 24576 &&
                    fields.put(data[i].substring(0, at), data[i].substring(at + 1)) == null,
                    "An archived operation needs reconciliation.");
            }
            need(Integer.toString(depth - 1).equals(fields.getOrDefault("history.count", "0")),
                "A previous archive link is missing.");
            return new Receipt(host, data, priorVersion, data[n+1], fields);
        }

        Receipt archived(int epoch)
        {
            int depth = historyDepth();
            Receipt row = receipt();
            need(epoch < row.approvalRevision && epoch >= row.approvalRevision - depth,
                "Choose an archived approval on this host.");
            while (row.approvalRevision > epoch) row = previous(row, depth--);
            return row;
        }

        void unspentDraft(String draft)
        {
            int depth = historyDepth();
            Receipt row = receipt();
            while (true)
            {
                int spent = Integer.parseInt(row.facts.getOrDefault("spent", "0"));
                need(spent >= 0 && spent <= 128, "Inspect the publication register.");
                for (int i = 0; i < spent; ++i)
                {
                    String used = row.facts.get("used." + i);
                    need(used != null && !used.equals(draft), "This draft already used its relic credit.");
                }
                if (depth == 0) return;
                row = previous(row, depth--);
            }
        }

        void clearFreight()
        {
            need("M404".equals(identity[5]), "Only a settled cargo record can be reused here.");
            rows.keySet().removeIf(name -> !name.startsWith("history."));
        }

        /** An operator calls this only after pinning the reviewed successor
         * on the SAME authority. Archiving happens first. Recover a partial
         * archive only if the entire original journal is byte-for-byte equal. */
        Receipt migrate(long observed, String migration) throws InterruptedException
        {
            need(before != null && migration != null, "Review the original journal and migration ID.");
            if (current)
            {
                need(has("history.version") && number("history.version") == observed &&
                    migration.equals(value("history.migration")) &&
                    migration.equals(outpost_extension.approvedMigration(entry, value("history.pin"))),
                    "This approval has no matching migration to resume.");
                return receipt();
            }
            expect(observed);
            int epoch = Integer.parseInt(identity[7]);
            need(epoch > 0 && (long)epoch + 1 == entry.integer("revision") &&
                migration.equals(outpost_extension.approvedMigration(entry, identity[8])),
                "Use the signed successor of this exact approval and the independently reviewed migration ID.");
            need(!pending() && !has("move") && !has("route") && !has("deposit") && !has("pickup"),
                "Finish the original bank or item movement before migration.");
            switch (identity[5])
            {
                case "M204":
                    phase("empty", "leased");
                    need((!has("suite") || owns("suite", terms.object("room"))) &&
                        (!is("leased") || now() >= number("end")), "Keep the suite identity and finish its lease.");
                    for (String name : rows.keySet())
                        need(!name.startsWith("stored."), "Return all belongings to their recorded tenants first.");
                    break;
                case "M271":
                    phase("empty", "released", "published", "deposited");
                    need(!has("slot") || value("slot").equals(terms.value("slot")), "Keep the original relic slot.");
                    break;
                case "M404":
                    phase("empty", "unloaded");
                    need(!has("buyer") && !has("sale") && !has("seller") &&
                        (is("empty") || has("moved.unload") && owns("device", terms.object("device"))),
                        "Settle the crawler sale and unload the approved control device first.");
                    break;
                default: throw new IllegalArgumentException("This register does not support an in-place migration.");
            }
            int depth = historyDepth();
            need(depth < MAX_ARCHIVES, "The protected history is full. Keep the original records for operator review.");
            if (depth > 0) archived(epoch - depth);
            String archive = archiveKey(epoch);
            need(version < Long.MAX_VALUE && Arrays.equals(before, read()), "The current operation changed before migration.");
            if (!hasObjVar(host, archive))
                need(setObjVar(host, archive, before), "The original journal could not be archived.");
            need(Arrays.equals(before, getStringArrayObjVar(host, archive)), "A different record already owns this archive.");
            rows.clear();
            put("history.count", depth + 1);
            put("history.pin", identity[8]);
            put("history.version", version);
            put("history.migration", migration);
            put("history.rollback", entry.value("rollback"));
            identity[7] = entry.value("revision");
            identity[8] = entry.fingerprint;
            identity[9] = outpost_extension.binding(entry).fingerprint;
            identity[10] = entry.value("configurationSha256");
            current = true;
            return save("empty");
        }

        // The original robe has physically returned. A subsequent signed
        // ceremony can reuse the same object without recycling a receipt.
        void renewRobe() throws InterruptedException
        {
            phase("returned");
            need("M064".equals(identity[5]) && !pending() && !has("move"), "Finish the previous robe return.");
            String previous = value("guest");
            rows.clear();
            put("previous", previous);
            identity[7] = entry.value("revision");
            identity[8] = entry.fingerprint;
            identity[9] = outpost_extension.binding(entry).fingerprint;
            identity[10] = entry.value("configurationSha256");
            current = true;
        }

        void expect(long expected)
        {
            need(version == expected, "The operation changed. Read its current receipt and confirm again.");
        }

        void phase(String... allowed)
        {
            for (String s : allowed)
                if (state.equals(s)) return;
            throw new IllegalArgumentException("This action is unavailable in phase " + state + ".");
        }

        boolean is(String s) { return state.equals(s); }
        boolean current() { return current; }
        boolean has(String k) { return rows.containsKey(k); }
        boolean pending() { return has("bank.tag"); }
        String value(String k)
        {
            String v = rows.get(k);
            need(v != null, "An operation record is missing. Reconcile its receipt.");
            return v;
        }
        int count(String k) { return Integer.parseInt(value(k)); }
        long number(String k) { return Long.parseLong(value(k)); }
        obj_id object(String k) { return ref(value(k)); }
        boolean owns(String k, obj_id who) { return has(k) && same(object(k), who); }

        void put(String k, Object value)
        {
            need(value != null && k.matches("[a-zA-Z0-9_.-]{1,96}"), "Invalid server receipt field.");
            String v = value instanceof obj_id ? code((obj_id)value) : value.toString();
            need(v.length() <= 384 && v.matches("[!-~]+"), "Bound the recorded identity or field value.");
            rows.put(k, v);
        }

        void drop(String... keys)
        {
            for (String k : keys) rows.remove(k);
        }

        Receipt receipt() { return new Receipt(this); }

        /** The M134 station holds the only writable registry until the
         * initialized egg leaves. Its successor is the actual egg, then the
         * verified native device. Never replace a different receipt or pin. */
        Receipt carryLineage(obj_id target)
        {
            local(target);
            boolean releasing = is("sealed") && owns("station", host) && owns("egg", target);
            boolean hatching = is("linking") && owns("egg", host) && owns("device", target);
            need("M134".equals(identity[5]) && (releasing || hatching) && !same(host, target) &&
                owns("allocation", object("egg")) && same(getSelf(), host) && Arrays.equals(before, read()),
                "Use the original lineage receipt and its recorded destination.");
            String[] copy = before.clone();
            copy[2] = code(target);
            // A hatched device exists independently of final shell cleanup.
            // The shell keeps its linking state until destruction succeeds.
            String phase = hatching ? "hatched" : "sealed";
            copy[identity.length + 1] = phase;
            String prefix = "outpost.extensions." + identity[3];
            String name = prefix + ".entry";
            String pin = prefix + ".pin";
            if (!hasObjVar(target, name)) need(setObjVar(target, name, entry.id), "Could not bind this lineage.");
            need(entry.id.equals(binding(target, name)), "Another entry owns this lineage.");
            if (!hasObjVar(target, pin)) need(setObjVar(target, pin, entry.fingerprint), "Could not pin this lineage.");
            requirePeer(entry, target);
            if (!hasObjVar(target, key)) need(setObjVar(target, key, copy), "Could not copy the original lineage.");
            need(Arrays.equals(copy, getStringArrayObjVar(target, key)) && Arrays.equals(before, read()),
                "Keep the original specimen for reconciliation.");
            return new Receipt(target, identity, version, phase, rows);
        }

        Receipt save(String next)
        {
            local(host);
            need(same(host, getSelf()) && Arrays.equals(before, read()) && version < Long.MAX_VALUE,
                "The ledger changed while handling this action. Read it again.");
            int width = identity.length;
            String[] data = Arrays.copyOf(identity, width + 2 + rows.size());
            data[width++] = Long.toString(version + 1);
            data[width++] = next;
            int size = 0;
            for (Map.Entry<String,String> f : rows.entrySet())
            {
                data[width] = f.getKey() + "=" + f.getValue();
                size += data[width++].length();
            }
            need(data.length <= 512 && size <= 24576, "Reconcile this full ledger before accepting more entries.");
            need(setObjVar(host, key, data) && Arrays.equals(data, read()),
                "The server could not confirm this receipt. Inspect the owner before continuing.");
            before = data;
            ++version;
            state = next;
            return receipt();
        }

        /**
         * Preserve the original physical object throughout delivery. If a move
         * finishes before the final write, the next call recognizes its exact
         * destination. A different location never authorizes a second award.
         */
        void move(String tag, obj_id item, obj_id from, obj_id to) throws InterruptedException
        {
            String claim = code(item) + ":" + code(from) + ":" + code(to);
            String done = "moved." + tag;
            if (has(done))
            {
                need(claim.equals(value(done)), "This movement already has a different receipt.");
                return;
            }
            need(!pending() && !same(from, to), "Another operation is pending.");
            local(item);
            need(!isInSecureTrade(item), "Finish the secure trade first.");
            if (has("move"))
                need(tag.equals(value("move")) && claim.equals(value("route")), "Resume the original delivery.");
            else
            {
                need(same(from, getContainedBy(item)), "The original item left its reserved location.");
                spaceFor(item, to);
                put("move", tag);
                put("route", claim);
                save(state);
            }
            if (!same(to, getContainedBy(item)))
            {
                need(same(from, getContainedBy(item)), "Reconcile the original object before trying again.");
                spaceFor(item, to);
                need(putIn(item, to) && same(to, getContainedBy(item)), "The original transfer is still pending.");
            }
            drop("move", "route");
            put(done, claim);
            save(state);
        }

        // A callback, not an account balance difference or a timer, changes
        // a submitted payment to paid or declined. Keep at most one in flight.
        boolean pay(String tag, obj_id source, obj_id target, int amount) throws InterruptedException
        {
            String route = code(source) + ":" + code(target) + ":" + amount;
            need(amount > 0 && !same(source, target) && !has("move"), "Finish the previous movement before paying.");
            if (has("paid." + tag))
            {
                need(route.equals(value("paid." + tag)), "This receipt covers a different payment.");
                return true;
            }
            if (pending())
            {
                need(tag.equals(value("bank.tag")) && route.equals(value("bank.route")), "Awaiting a different payment.");
                return false;
            }
            local(source);
            // Native success confirms the debit and queues the destination
            // credit. It never checks whether a player target still exists.
            // Only our own registered account can be a non-player recipient.
            need(same(host, target) || playerExists(target),
                "Restore the original recipient before submitting this payment.");
            need(hasScript(host, "outpost.ledger.account"), "Install the ledger account callback on the registered host.");
            need(getBankBalance(source) >= amount, "The source has insufficient banked credits.");
            put("bank.tag", tag);
            put("bank.route", route);
            put("bank.at", now());
            put("bank.nonce", version + 1);
            drop("declined");
            save(state);
            dictionary d = new dictionary();
            d.put("op", entry.id);
            d.put("feature", identity[5]);
            d.put("anchor", host);
            d.put("pin", identity[8]);
            d.put("nonce", value("bank.nonce"));
            d.put("tag", tag);
            d.put("route", route);
            if (!transferBankCreditsTo(source, target, amount, "outpostLedgerPaid", "outpostLedgerDeclined", d))
                bankResult(d, false);
            return false;
        }

        void bankResult(dictionary d, boolean paid)
        {
            if (!pending() || !entry.id.equals(d.getString("op")) || !same(host, d.getObjId("anchor")) ||
                !identity[5].equals(d.getString("feature")) || !identity[8].equals(d.getString("pin")) ||
                !value("bank.nonce").equals(d.getString("nonce")) || !value("bank.tag").equals(d.getString("tag")) ||
                !value("bank.route").equals(d.getString("route")))
                return;
            String tag = value("bank.tag");
            if (paid) put("paid." + tag, value("bank.route"));
            else put("declined", tag);
            drop("bank.tag", "bank.route", "bank.at", "bank.nonce");
            save(state);
        }
    }

    /** Only the two named server callbacks may pass native bank results here. */
    protected static void completeBank(obj_id host, dictionary d, boolean paid) throws InterruptedException
    {
        if (d == null || d.getString("op") == null || d.getString("feature") == null) return;
        String id = d.getString("op");
        Entry rule;
        switch (d.getString("feature"))
        {
            case "M005": rule = outpost_extension.require(id, "M005"); break;
            case "M187": rule = outpost_extension.require(id, "M187"); break;
            case "M188": rule = outpost_extension.require(id, "M188"); break;
            case "M190": rule = outpost_extension.require(id, "M190"); break;
            case "M198": rule = outpost_extension.require(id, "M198"); break;
            case "M204": rule = outpost_extension.require(id, "M204"); break;
            case "M272": rule = outpost_extension.require(id, "M272"); break;
            case "M468": rule = outpost_extension.require(id, "M468"); break;
            default: return;
        }
        Book b = new Book(rule, host);
        long before = b.version;
        b.bankResult(d, paid);
        if (before == b.version || outpost_ledger_payment.service(rule.value("feature")) == null ||
            !hasScript(host, "outpost.ledger.counter") || !id.equals(binding(host, "outpost.ledgerUse"))) return;
        // The matching bank receipt is durable before trying the next step.
        // The queued target credit, item or player may not be available yet.
        try { outpost_ledger_payment.afterBank(b, d.getString("tag"), paid); }
        catch (IllegalArgumentException | IllegalStateException unavailable)
        {
            // Retain this exact debt or pickup for recovery at the counter.
        }
        sendDirtyObjectMenuNotification(host);
    }
}
