package script.library;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Typed server-facing projections. A record is only shown through its own authorization check. */
public final class outpost_social_disclosure extends outpost_social
{
    private outpost_social_disclosure() {}

    private static void append(StringBuilder out, String value)
    {
        if (value == null) out.append("-;");
        else out.append(value.length()).append(':').append(value);
    }

    // M059. Encode the stock OnImageDesignValidate fields without delimiter or float rounding ambiguity.
    public static final class SalonOffer
    {
        final String digest;
        private final obj_id designer, customer;
        private final int started;

        public SalonOffer(obj_id designer, obj_id customer, obj_id terminal, int startingTime, int designType,
            boolean newHairSet, String newHairAsset, String hairData, int fee, int paid, String[] morphKeys,
            float[] morphValues, String[] colorKeys, int[] colorValues, String holo)
        {
            check(isIdValid(designer) && isIdValid(customer) && !designer.equals(customer)
                && startingTime >= 0 && designType >= 0 && fee >= 0 && paid == fee, "Exact salon terms required");
            this.designer = designer;
            this.customer = customer;
            this.started = startingTime;
            StringBuilder data = new StringBuilder();
            append(data, identity(designer));
            append(data, identity(customer));
            append(data, isIdValid(terminal) ? identity(terminal) : null);
            data.append(startingTime).append('/').append(designType).append('/').append(newHairSet)
                .append('/').append(fee).append('/').append(paid).append(';');
            append(data, newHairAsset);
            append(data, hairData);
            append(data, holo);
            check((morphKeys == null ? morphValues == null : morphValues != null && morphKeys.length == morphValues.length)
                && (colorKeys == null ? colorValues == null : colorValues != null && colorKeys.length == colorValues.length),
                "Incomplete salon preview");
            Set<String> names = new HashSet<>();
            data.append(morphKeys == null ? -1 : morphKeys.length).append(';');
            if (morphKeys != null)
                for (int i = 0; i < morphKeys.length; ++i)
                {
                    check(morphKeys[i] != null && !morphKeys[i].isEmpty() && names.add(morphKeys[i])
                        && Float.isFinite(morphValues[i]), "Invalid salon morph");
                    append(data, morphKeys[i]);
                    data.append(Float.floatToIntBits(morphValues[i])).append(';');
                }
            data.append(colorKeys == null ? -1 : colorKeys.length).append(';');
            if (colorKeys != null)
                for (int i = 0; i < colorKeys.length; ++i)
                {
                    check(colorKeys[i] != null && !colorKeys[i].isEmpty() && names.add(colorKeys[i]), "Invalid salon index");
                    append(data, colorKeys[i]);
                    data.append(colorValues[i]).append(';');
                }
            digest = hash(data.toString());
        }
    }

    private static boolean present(Book b, SalonOffer offer)
    {
        return offer != null && b.host.equals(offer.designer) && playerHere(b.host) && b.here(offer.customer)
            && canSee(b.host, offer.customer) && hasScript(b.host, "systems.image_designer.image_designer_response");
    }

    public static long quoteSalon(String id, obj_id designer, SalonOffer offer) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M059");
        Book b = new Book(e, designer, "seconds");
        check(present(b, offer) && offer.started != b.numOr("consumed", -1), "Open a fresh salon session");
        b.put("quote", b.next());
        b.put("customer", offer.customer);
        b.put("digest", offer.digest);
        b.put("until", b.until("seconds"));
        b.rows.remove("approved");
        long quote = b.commit();
        b.witness("quote");
        return quote;
    }

    /** Call before either participant edits any field, including incomplete hair or credit edits. */
    public static boolean retractSalon(String id, obj_id designer, obj_id actor, long quote)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M059");
        Book b = new Book(e, designer, "seconds");
        if (!b.has("quote") || b.num("quote") != quote || !(designer.equals(actor) || b.is("customer", actor)))
            return false;
        b.rows.remove("quote");
        b.rows.remove("approved");
        b.rows.remove("digest");
        b.rows.remove("customer");
        b.rows.remove("until");
        b.commit();
        return true;
    }

    public static boolean reviewSalon(String id, obj_id designer, obj_id customer, long quote,
        SalonOffer preview, boolean accept) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M059");
        Book b = new Book(e, designer, "seconds");
        check(b.is("customer", customer) && b.num("quote") == quote && playerHere(customer),
            "Wrong customer or an earlier preview");
        boolean approved = accept && present(b, preview) && b.alive("until") && b.witnessed("quote")
            && b.matches("digest", preview.digest);
        if (approved) b.put("approved", quote);
        else
        {
            b.rows.remove("quote");
            b.rows.remove("approved");
            b.rows.remove("digest");
            b.rows.remove("customer");
            b.rows.remove("until");
        }
        b.commit();
        return approved;
    }

    /** A synchronous gate after the stock checks and before the first cost or appearance mutation. */
    public static boolean consumeSalon(String id, obj_id designer, long quote, SalonOffer current, boolean accepted)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M059");
        Book b = new Book(e, designer, "seconds");
        if (!b.has("quote") || b.num("quote") != quote) return false;
        boolean ok = accepted && present(b, current) && b.is("customer", current.customer) && b.alive("until")
            && b.has("approved") && b.num("approved") == quote && b.witnessed("quote") && b.matches("digest", current.digest)
            && current.started != b.numOr("consumed", -1);
        b.rows.remove("approved");
        b.rows.remove("quote");
        b.rows.remove("digest");
        b.rows.remove("customer");
        b.rows.remove("until");
        if (ok) b.put("consumed", current.started);
        b.commit();
        return ok;
    }

    // M229. The public fields are a closed list from the approved source. No owner data is interpolated.
    static Book office(Entry e, obj_id host) throws InterruptedException
    {
        return new Book(e, host, "city", "clerk", "permit", "zone", "use", "ends");
    }

    static boolean validClerk(Book b)
    {
        int city = b.amount("city");
        if (outpost_extension.binding(b.rule).integer("organization") != city || !cityExists(city)) return false;
        obj_id hall = cityGetCityHall(city);
        if (!live(hall) || !isIdValid(cityGetLeader(city)) || getLocation(b.host) == null) return false;
        obj_id[] rooms = getCellIds(hall);
        if (!b.host.equals(hall) && (rooms == null || !Arrays.asList(rooms).contains(getLocation(b.host).cell)))
            return false;
        obj_id[] citizens = cityGetCitizenIds(city);
        return citizens != null && Arrays.asList(citizens).contains(b.subject("clerk"));
    }

    public static long postPermit(String id, obj_id kiosk, obj_id clerk) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M229");
        Book b = office(e, kiosk);
        check(b.rows.isEmpty() && validClerk(b) && b.here(clerk) && b.subject("clerk").equals(clerk)
            && b.now < b.amount("ends"), "Only the approved clerk can post this permit once");
        b.put("mayor", cityGetLeader(b.amount("city")));
        b.put("published", b.next());
        return b.commit();
    }

    public static final class PublicPermit
    {
        public final long revision;
        public final String number, zone, use;
        public final int expires;
        private PublicPermit(Book b)
        {
            revision = b.version;
            number = plain(b.setting("permit"));
            zone = plain(b.setting("zone"));
            use = plain(b.setting("use"));
            expires = b.amount("ends");
        }
    }

    public static PublicPermit notice(String id, obj_id kiosk, obj_id citizen) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M229");
        Book b = office(e, kiosk);
        return b.has("published") && b.now < b.amount("ends") && b.here(citizen) && validClerk(b)
            && b.is("mayor", cityGetLeader(b.amount("city"))) ? new PublicPermit(b) : null;
    }

    public static long withdrawPermit(String id, obj_id kiosk, obj_id actor, long revision) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M229");
        Book b = office(e, kiosk);
        b.expect(revision);
        check(b.has("published") && playerHere(actor) && (b.subject("clerk").equals(actor)
            || actor.equals(cityGetLeader(b.amount("city")))), "Current mayor or original clerk required");
        b.rows.remove("published");
        b.put("withdrawn", b.next());
        return b.commit();
    }

    // M275. A holocron copy must match its approved, non-progress portion as well as its author.
    private static String chronicle(obj_id quest)
    {
        StringBuilder body = new StringBuilder();
        append(body, getPlayerQuestTitle(quest));
        append(body, getPlayerQuestDescription(quest));
        String[] tasks = getPlayerQuestTasks(quest);
        check(tasks != null && tasks.length > 0, "No published objectives");
        body.append(tasks.length).append(';');
        for (int i = 0; i < tasks.length; ++i)
        {
            append(body, tasks[i]);
            append(body, getPlayerQuestTaskTitle(quest, i));
            append(body, getPlayerQuestTaskDescription(quest, i));
        }
        return hash(body.toString());
    }

    static Book publication(Entry e, obj_id board) throws InterruptedException
    {
        return new Book(e, board, "chronicler", "publication", "ratings");
    }

    // Receipt delivery stays local to the finisher. The board can be on another process or unloaded.
    static final String TRACKED = "outpost.social.chronicle.watch";

    private static String proofKey(Entry e)
    {
        return "outpost.social." + e.value("scope") + ".completion";
    }

    private static boolean submittedBy(obj_id reader, obj_id quest, obj_id author)
    {
        return live(quest) && quest.isAuthoritative() && !quest.isBeingDestroyed()
            && getGameObjectType(quest) == GOT_chronicles_quest_holocron && !isPlayerQuestRecipe(quest)
            && !isInSecureTrade(quest) && !reader.equals(author)
            && author.equals(getObjIdObjVar(quest, pgc_quests.PCG_QUEST_CREATOR_ID_OBJVAR))
            && hasObjVar(quest, pgc_quests.PCG_QUEST_CREATOR_STATIONID_OBJVAR)
            && getIntObjVar(quest, pgc_quests.PCG_QUEST_CREATOR_STATIONID_OBJVAR) != getPlayerStationId(reader);
    }

    private static boolean completedBy(obj_id reader, obj_id quest)
    {
        // Stock reinitializes task progress after completion. These are the durable finisher fields
        // used by the holocron's own rating interaction.
        int finished = getIntObjVar(quest, pgc_quests.PCG_QUEST_COMPLETED_TIME);
        return finished > 0 && finished <= getCalendarTime() && reader.equals(getOwner(quest))
            && reader.equals(getObjIdObjVar(quest, pgc_quests.PCG_QUEST_COMPLETE_OBJVAR));
    }

    private static boolean edition(Book b, obj_id reader, obj_id quest) throws InterruptedException
    {
        return b.here(reader) && reader.isAuthoritative() && submittedBy(reader, quest, b.subject("chronicler"))
            && reader.equals(pgc_quests.getQuestPlayer(quest)) && b.setting("publication").equals(chronicle(quest));
    }

    private static String[] mark(Book b, obj_id reader, obj_id quest)
    {
        int start = getIntObjVar(quest, pgc_quests.PCG_QUEST_ACTIVATED_TIME);
        check(start > 0 && start <= b.now, "This holocron has no current activation");
        return new String[]{ b.rule.id, b.rule.fingerprint, identity(b.host), b.setting("chronicler"),
            b.setting("publication"), identity(reader), identity(quest), Integer.toString(start) };
    }

    static boolean watching(Book b, obj_id reader, obj_id quest)
    {
        return hasObjVar(quest, TRACKED) && Arrays.equals(mark(b, reader, quest), getStringArrayObjVar(quest, TRACKED));
    }

    static obj_id copyAtBoard(Book b, obj_id reader, boolean done) throws InterruptedException
    {
        if (!b.here(reader) || !reader.isAuthoritative()) return null;
        obj_id[] copies = done ? getContents(utils.getInventoryContainer(reader))
            : pgc_quests.getActivateQuestHolocrons(reader);
        if (copies != null)
            for (obj_id q : copies)
            {
                if (!live(q) || getGameObjectType(q) != GOT_chronicles_quest_holocron) continue;
                if (done ? !completedBy(reader, q) : hasObjVar(q, pgc_quests.PCG_QUEST_COMPLETE_OBJVAR)) continue;
                if (edition(b, reader, q)) return q;
            }
        return null;
    }

    /** A real, running copy is enrolled only by its own reader at this publication's board. */
    public static boolean trackChronicle(String id, obj_id board, obj_id reader, obj_id quest, boolean enable)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M275");
        Book b = publication(e, board);
        if (!isIdValid(quest) || !quest.equals(copyAtBoard(b, reader, false))) return false;
        if (!enable)
        {
            if (!watching(b, reader, quest)) return false;
            removeObjVar(quest, TRACKED);
            return !hasObjVar(quest, TRACKED);
        }
        if (b.has("eligible/" + identity(reader))) return false;
        if (hasObjVar(quest, TRACKED))
        {
            String[] prior = getStringArrayObjVar(quest, TRACKED);
            if (prior == null || prior.length != 8) return false;
            if (identity(reader).equals(prior[5]) && mark(b, reader, quest)[7].equals(prior[7]))
                return watching(b, reader, quest);
        }
        return setObjVar(quest, TRACKED, mark(b, reader, quest)) && watching(b, reader, quest);
    }

    /** Native completion only. No message or caller-supplied completion flag can create this record. */
    static void finished(obj_id reader, obj_id quest, int completed)
    {
        if (!isIdValid(reader) || !reader.isAuthoritative() || !live(quest) || !hasObjVar(quest, TRACKED)) return;
        String[] route = getStringArrayObjVar(quest, TRACKED);
        if (route == null || route.length != 8 || route[0] == null) return;
        Entry e = outpost_extension.require(route[0], "M275");
        if (!e.fingerprint.equals(route[1]) || !identity(reader).equals(route[5]) || !identity(quest).equals(route[6])
            || completed != getIntObjVar(quest, pgc_quests.PCG_QUEST_COMPLETED_TIME) || !completedBy(reader, quest)
            || !submittedBy(reader, quest, object(route[3])) || positive(route[7]) > completed
            || positive(route[7]) != getIntObjVar(quest, pgc_quests.PCG_QUEST_ACTIVATED_TIME)
            || !chronicle(quest).equals(route[4])) return;
        String text = "\n" + outpost_extension.configurationText(e);
        if (!text.contains("\nhost=" + route[2] + "\n") || !text.contains("\nchronicler=" + route[3] + "\n")
            || !text.contains("\npublication=" + route[4] + "\n")) return;
        String[] proof = Arrays.copyOf(route, 9);
        proof[8] = Integer.toString(completed);
        String key = proofKey(e);
        if (hasObjVar(reader, key))
        {
            String[] earlier = getStringArrayObjVar(reader, key);
            if (earlier == null || earlier.length != 9 || !e.id.equals(earlier[0])
                || !e.fingerprint.equals(earlier[1]) || !identity(reader).equals(earlier[5])) return;
        }
        check(setObjVar(reader, key, proof) && Arrays.equals(proof, getStringArrayObjVar(reader, key)),
            "The completed holocron can be presented at the board");
    }

    static obj_id recorded(Book b, obj_id reader)
    {
        String key = proofKey(b.rule);
        if (!b.here(reader) || !reader.isAuthoritative() || !hasObjVar(reader, key)) return null;
        String[] proof = getStringArrayObjVar(reader, key);
        if (proof == null || proof.length != 9 || !b.rule.id.equals(proof[0]) || !b.rule.fingerprint.equals(proof[1])
            || !identity(b.host).equals(proof[2]) || !b.setting("chronicler").equals(proof[3])
            || !b.setting("publication").equals(proof[4]) || !identity(reader).equals(proof[5])
            || positive(proof[7]) > positive(proof[8]) || positive(proof[8]) > b.now) return null;
        return object(proof[6]);
    }

    private static long eligibleReview(Book b, obj_id reader)
    {
        String key = "eligible/" + identity(reader);
        if (b.has(key)) return b.num(key);
        b.put(key, b.next());
        return b.commit();
    }

    public static long presentCompletion(String id, obj_id board, obj_id reader, obj_id original)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M275");
        Book b = publication(e, board);
        check(isIdValid(original) && original.equals(recorded(b, reader)), "No corresponding Chronicle completion");
        long ticket = eligibleReview(b, reader);
        // Commit eligibility before deleting the receipt. Repeated deliveries can never clear a hold.
        removeObjVar(reader, proofKey(e));
        return ticket;
    }

    /** A retained stock completion can be presented directly, even when tracking was never selected. */
    public static long completedChronicle(String id, obj_id board, obj_id reader, obj_id quest)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M275");
        Book b = publication(e, board);
        check(edition(b, reader, quest) && completedBy(reader, quest), "No matching completed published quest");
        return eligibleReview(b, reader);
    }

    public static long rateChronicle(String id, obj_id board, obj_id reader, long eligibility, int rating)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M275");
        Book b = publication(e, board);
        check(playerHere(reader), "Only an eligible questor can rate this revision");
        String who = identity(reader);
        check(b.num("eligible/" + who) == eligibility && !b.has("rating/" + who) && !b.has("held/" + who)
            && contains(b.setting("ratings").split(","), Integer.toString(rating)), "Review unavailable or already recorded");
        b.put("rating/" + who, rating);
        b.put("revision/" + who, b.next());
        return b.commit();
    }

    public static long withdrawRating(String id, obj_id board, obj_id actor, obj_id reader, long shown)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M275");
        Book b = publication(e, board);
        check(playerHere(actor) && isIdValid(reader) && (actor.equals(reader) || isGod(actor)), "Not the reviewer or moderator");
        String who = identity(reader);
        check(b.has("rating/" + who) && b.num("revision/" + who) == shown, "Earlier review");
        b.rows.remove("rating/" + who);
        b.rows.remove("revision/" + who);
        if (!actor.equals(reader)) b.put("held/" + who, shown);
        b.put("eligible/" + who, b.next());
        return b.commit();
    }

    public static boolean clearRatingHold(String id, obj_id board, obj_id moderator, obj_id reader, long revision)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M275");
        Book b = publication(e, board);
        check(playerHere(moderator) && isGod(moderator) && isIdValid(reader), "Server moderation is required");
        String key = identity(reader);
        if (!b.has("held/" + key) || b.num("held/" + key) != revision) return false;
        b.rows.remove("held/" + key);
        b.put("eligible/" + key, b.next());
        b.commit();
        return true;
    }

    public static final class Ratings
    {
        public final int count;
        public final long sum;
        private Ratings(int count, long sum)
        {
            this.count = count;
            this.sum = sum;
        }
    }

    public static Ratings discover(String id, obj_id board, obj_id reader) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M275");
        Book b = publication(e, board);
        check(b.here(reader), "Approach the discovery board");
        int count = 0;
        long total = 0;
        for (Map.Entry<String,String> row : b.rows.entrySet())
            if (row.getKey().startsWith("rating/"))
            {
                ++count;
                total = Math.addExact(total, positive(row.getValue()));
            }
        return new Ratings(count, total);
    }

    // M359. Only typed action classes can escape to an enrolled gallery. Never pass object handles to the UI.
    public enum DuelAction { ATTACK, BLOCK, EVADE, PAUSED }

    private static boolean hidden(obj_id actor) throws InterruptedException
    {
        return !playerHere(actor) || stealth.hasServerCoverState(actor) || stealth.hasInvisibleBuff(actor);
    }

    static boolean balcony(Book b, obj_id viewer)
    {
        return b.inVolume(viewer) && !viewer.equals(b.subject("left")) && !viewer.equals(b.subject("right"))
            && hasTriggerVolume(b.host, b.setting("pit")) && !isInTriggerVolume(b.host, b.setting("pit"), viewer);
    }

    /** Invoke synchronously at a confirmed server combat event, with no queue of old visibility results. */
    public static DuelAction spectator(String id, obj_id host, obj_id viewer, DuelAction action)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M359");
        Book b = new Book(e, host, "volume", "pit", "left", "right", "starts", "ends");
        return projection(b, viewer, action);
    }

    static DuelAction projection(Book b, obj_id viewer, DuelAction action) throws InterruptedException
    {
        b.calendar();
        obj_id host = b.host;
        check(balcony(b, viewer) && action != null, "Outside the viewing balcony");
        obj_id left = b.subject("left"), right = b.subject("right");
        String pit = b.setting("pit");
        if (hidden(left) || hidden(right) || !pvpIsDueling(left, right) || !pvpIsDueling(right, left)
            || !hasTriggerVolume(host, pit) || !isInTriggerVolume(host, pit, left) || !isInTriggerVolume(host, pit, right)
            || b.inVolume(left) || b.inVolume(right) || !canSee(viewer, left) || !canSee(viewer, right))
            return null;
        return action;
    }

    /** Gate spectator target and attack dispatch. Clear a prior lock without changing either combatant. */
    public static boolean allowGalleryTarget(String id, obj_id host, obj_id viewer, obj_id intended)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M359");
        Book b = new Book(e, host, "volume", "pit", "left", "right", "starts", "ends");
        b.calendar();
        check(balcony(b, viewer), "Only for the enrolled balcony");
        obj_id left = b.subject("left"), right = b.subject("right");
        obj_id prior = getLookAtTarget(viewer);
        if (left.equals(prior) || right.equals(prior)) setLookAtTarget(viewer, null);
        return isIdValid(intended) && !left.equals(intended) && !right.equals(intended);
    }
}
