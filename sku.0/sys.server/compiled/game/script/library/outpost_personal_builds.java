package script.library;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import script.obj_id;
import script.library.outpost_release.Entry;

/** No preview mutates equipment, grants expertise, requests payment or advances an egg.
 *  An authoritative native action must revalidate the complete accepted quote. */
public final class outpost_personal_builds extends outpost_personal
{
    private outpost_personal_builds() {}

    public static final class Fit
    {
        public final int before;
        public final int after;
        public final int delta;
        public final String stat;
        final String context;

        Fit(int before, int after, String stat, String context)
        {
            this.before = before;
            this.after = after;
            this.delta = Math.subtractExact(after, before);
            this.stat = stat;
            this.context = context;
        }
    }

    /** An additive wearable slot. Reject other stacking models or a different live cap. */
    public static Fit preview(String id, obj_id actor, obj_id proposed, String slot,
        long modifierRevision, long fitRevision, boolean nativeFitApproved) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M095");
        Terms terms = personal(rule, actor);
        ensure(liveObject(proposed) && !utils.isEquipped(proposed) && nativeFitApproved &&
            utils.isNestedWithin(proposed, actor) && canEquipWearable(actor, proposed) &&
            modifierRevision > 0 && fitRevision > 0, "Recheck the wearable and its owner");
        String stat = terms.string("stat");
        int limit = terms.number("cap");
        // SharedGame::maxCreatureSkillModBonus limits only the enhancement.
        // Match ConfigSharedGame::install and CreatureObject::getEnhancedModValue.
        String configured = getConfigSetting("SharedGame","maxCreatureSkillModBonus");
        int nativeLimit = configured == null || configured.isEmpty() ? 25 : Integer.parseInt(configured);
        int base = getSkillStatisticModifier(actor, stat);
        int raw = getEnhancedSkillStatisticModifierUncapped(actor, stat);
        int rawBonus = Math.subtractExact(raw, base);
        int current = getEnhancedSkillStatisticModifier(actor, stat);
        ensure(limit == nativeLimit && current == Math.addExact(base, Math.min(limit, rawBonus)),
            "The installed cap does not match this additive policy");
        int bonus = getSkillModBonus(proposed, stat);
        StringBuilder sources = new StringBuilder(rule.fingerprint).append(':').append(oid(actor))
            .append(':').append(oid(proposed)).append(':').append(bonus).append(':').append(slot)
            .append(':').append(base).append(':').append(limit).append(':').append(raw)
            .append(':').append(modifierRevision).append(':').append(fitRevision);
        boolean eligible = false;
        int subtract = 0;
        for (String key : terms.string("slots").split(","))
        {
            obj_id prior = getObjectInSlot(actor, key);
            int contribution = 0;
            if (isIdValid(prior))
            {
                ensure(liveObject(prior) && utils.isEquipped(prior), "The original fit changed");
                contribution = getSkillModBonus(prior, stat);
            }
            sources.append(':').append(isIdValid(prior) ? oid(prior) : "-").append(':').append(contribution);
            if (key.equals(slot)) { eligible = true; subtract = contribution; }
        }
        ensure(eligible, "This slot is outside the approved stacking group");
        int after = Math.addExact(base, Math.min(limit, Math.addExact(Math.subtractExact(rawBonus, subtract), bonus)));
        return new Fit(current, after, stat, sources.toString());
    }

    public static int recheckFit(String id, obj_id actor, obj_id proposed, String slot, long modifierRevision,
        long fitRevision, boolean nativeFitApproved, Fit accepted) throws InterruptedException
    {
        outpost_extension.require(id, "M095");
        Fit now = preview(id, actor, proposed, slot, modifierRevision, fitRevision, nativeFitApproved);
        ensure(accepted != null && now.context.equals(accepted.context) && now.before == accepted.before &&
            now.after == accepted.after, "The fitted set or modifiers changed. Review the new comparison");
        return now.after;
    }

    public static final class Preset
    {
        public final String name;
        public final int revision;
        public final String profession;
        private final String[] allocation;

        private Preset(String[] row)
        {
            ensure(row.length >= 4 && row.length <= 131, "Invalid expertise snapshot");
            this.name = row[0];
            this.revision = Integer.parseInt(row[1]);
            this.profession = row[2];
            this.allocation = Arrays.copyOfRange(row, 3, row.length);
        }

        public String[] nodes() { return allocation.clone(); }
    }

    private static String page(Terms terms, int slot)
    {
        ensure(slot > 0 && slot <= terms.number("presets"), "Preset slot outside this release");
        return "preset" + slot;
    }

    /** No character-supplied skill list. A new version captures the actor's actual allocation. */
    public static Preset saveBuild(String id, obj_id actor, int slot, String name, int expectedRevision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M114");
        String leaf = page(personal(rule, actor), slot);
        ensure(name != null && name.matches("[a-zA-Z0-9][a-zA-Z0-9 _-]{0,39}") && name.equals(name.trim()),
            "Use a short private preset name");
        String[] prior = previous(rule, actor, leaf);
        int rev = prior.length == 0 ? 0 : new Preset(prior).revision;
        ensure(expectedRevision == rev, "Another save changed this preset");
        String[] nodes = expertise.getExpertiseAllocation(actor);
        ensure(nodes != null && nodes.length > 0 && nodes.length <= 128, "No supported active allocation");
        String[] data = new String[nodes.length+3];
        data[0] = name;
        data[1] = Integer.toString(Math.incrementExact(rev));
        data[2] = tag(getSkillTemplate(actor));
        for (int i = 0; i < nodes.length; i++)
        {
            ensure(nodes[i].startsWith("expertise_") && hasSkill(actor, nodes[i]), "Active allocation changed");
            data[i+3] = tag(nodes[i]);
        }
        write(rule, actor, leaf, data);
        return new Preset(data);
    }

    public static Preset loadBuild(String id, obj_id actor, int slot) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M114");
        String[] row = previous(rule, actor, page(personal(rule, actor), slot));
        return row.length == 0 ? null : new Preset(row);
    }

    /** Read current counselor information without resetting skills, spending or
     * granting a substitute node. Native purchase is a separate, atomic call. */
    public static final class Consultation
    {
        public final int slots, fee, version;
        public final String[] skills;
        public final boolean outdated;

        private Consultation(int slots, obj_id actor, Preset preset) throws InterruptedException
        {
            this.slots = slots;
            fee = respec.getReallocationCost(actor);
            version = respec.getRespecVersion(actor);
            ensure(fee >= 0, "No current reallocation price");
            skills = preset == null ? new String[0] : preset.nodes();
            Set<String> selected = new HashSet<>(Arrays.asList(skills));
            boolean changed = preset != null && !preset.profession.equals(getSkillTemplate(actor));
            for (int i=0; i<skills.length; ++i)
            {
                String node = skills[i];
                boolean allowed = node.startsWith("expertise_") && expertise.isProfAllowedSkill(actor,node);
                String reason = allowed ? "" : "Unavailable   ";
                if (allowed)
                {
                    String[] required = getSkillPrerequisiteSkills(node);
                    if (required != null)
                        for (String req : required)
                            if (!(req.startsWith("expertise_") ? selected.contains(req) : hasSkill(actor,req)))
                            {
                                reason = "Missing " + req + "   ";
                                break;
                            }
                }
                changed |= !reason.isEmpty();
                skills[i] = reason + node;
            }
            outdated = changed;
        }
    }

    public static Consultation inspectBuild(String id, obj_id actor, obj_id counselor, int slot)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id,"M114");
        Terms terms = personal(rule,actor);
        ensure(liveObject(counselor) && !isPlayer(counselor) && hasScript(counselor,"conversation.respecseller") &&
            !isDead(counselor) && canSee(actor,counselor) &&
            separation(getLocation(actor),getLocation(counselor))*100 <= terms.number("counselorRangeCm"),
            "Return to the profession counselor");
        Preset preset = slot == 0 ? null : loadBuild(id,actor,slot);
        return new Consultation(terms.number("presets"),actor,preset);
    }

    public static final class Allocation
    {
        public final Preset preset;
        public final int credits;
        private final String context;
        private boolean consumed;
        private Allocation(Preset preset, int credits, String context)
        {
            this.preset = preset;
            this.credits = credits;
            this.context = context;
        }
    }

    /** Tree version, available points and the native allocator's legality check are server observations. */
    public static Allocation quoteBuild(String id, obj_id actor, int slot, obj_id counselor,
        long treeRevision, int pointBudget, boolean allocationLegal) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M114");
        Terms terms = personal(rule, actor);
        Preset saved = loadBuild(id, actor, slot);
        ensure(saved != null && saved.profession.equals(getSkillTemplate(actor)), "Choose a preset for the current profession");
        ensure(liveObject(counselor) && !isPlayer(counselor) && treeRevision > 0 &&
            separation(getLocation(actor), getLocation(counselor))*100 <= terms.number("counselorRangeCm") &&
            canSee(actor, counselor), "Return to the authorized counselor");
        Set<String> selected = new HashSet<>(Arrays.asList(saved.allocation));
        ensure(selected.size() == saved.allocation.length && selected.size() <= pointBudget, "Check the available expertise points");
        for (String node : saved.allocation)
        {
            ensure(node.startsWith("expertise_") && expertise.isProfAllowedSkill(actor, node),
                "Replace the unavailable expertise node " + node);
            String[] required = getSkillPrerequisiteSkills(node);
            if (required != null)
                for (String req : required)
                    ensure(req.startsWith("expertise_") ? selected.contains(req) : hasSkill(actor, req),
                        "Missing prerequisite for " + node);
        }
        ensure(allocationLegal, "The native allocator rejected the saved allocation");
        int fee = respec.getReallocationCost(actor);
        ensure(fee >= 0 && getTotalMoney(actor) >= fee, "Recheck available credits");
        String[] current = expertise.getExpertiseAllocation(actor);
        if (current == null) current = new String[0];
        Arrays.sort(current);
        return new Allocation(saved, fee, rule.fingerprint + ":" + oid(actor) + ":" + oid(counselor) + ":" +
            slot + ":" + saved.revision + ":" + treeRevision + ":" + pointBudget + ":" + Arrays.toString(current));
    }

    /** Return one reviewed allocation for the counselor to settle. Never reset or charge in the preview. */
    public static String[] acceptBuild(String id, obj_id actor, int slot, obj_id counselor,
        long treeRevision, int pointBudget, boolean allocationLegal, int acceptedFee, Allocation offer)
        throws InterruptedException
    {
        outpost_extension.require(id, "M114");
        Allocation current = quoteBuild(id, actor, slot, counselor, treeRevision, pointBudget, allocationLegal);
        ensure(offer != null, "The counselor needs a confirmed offer");
        synchronized (offer)
        {
            ensure(!offer.consumed && acceptedFee == offer.credits && offer.credits == current.credits &&
                offer.context.equals(current.context) && Arrays.equals(offer.preset.allocation, current.preset.allocation),
                "Review the current allocation and reallocation price");
            offer.consumed = true;
        }
        return current.preset.nodes();
    }

    private static void station(Entry rule, obj_id unit, obj_id breeder) throws InterruptedException
    {
        Terms terms = hosted(rule, unit);
        playerHere(breeder);
        ensure(terms.string("station").equals(oid(unit)) && sameId(incubator.getIncubatorActiveUser(unit), breeder) &&
            sameId(incubator.getActiveIncubator(breeder), unit), "The active breeder or incubator changed");
    }

    public static final class Session
    {
        public final int stage;
        public final int temperature;
        public final int nutrients;
        public final int nextEligible;
        public final String result;
        private Session(String value)
        {
            String[] row = value.split(":", -1);
            ensure(row.length == 5, "Invalid incubation history");
            stage = Integer.parseInt(row[0]);
            temperature = Integer.parseInt(row[1]);
            nutrients = Integer.parseInt(row[2]);
            nextEligible = Integer.parseInt(row[3]);
            result = row[4];
        }
    }

    /** Invoke after the original station has persisted the gauges, authoritative session and cooldown. */
    public static Session recordSession(String id, obj_id unit, obj_id breeder, long batch,
        int finished, String nativeOutcome) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M133");
        station(rule, unit, breeder);
        ensure(finished >= 1 && finished < incubator.SESSIONS_TO_HATCH && batch > 0,
            "Invalid incubation stage or batch");
        String[] old = previous(rule, unit, "batch");
        String owner = oid(breeder) + ":" + batch;
        if (old.length > 0 && owner.equals(old[0]) && old.length > finished)
        {
            Session prior = new Session(old[finished]);
            ensure(prior.result.equals(nativeOutcome), "The original result is already committed");
            return prior;
        }
        if (old.length != 0 && !owner.equals(old[0]))
        {
            ensure(old.length == incubator.SESSIONS_TO_HATCH && batch > exactLong(old[0].split(":")[1]),
                "Reconcile the previous incubator batch first");
            old = new String[0];
        }
        ensure(finished == Math.max(1,old.length) && incubator.getCurrentSessionNumber(unit) == finished + 1 &&
            hasObjVar(breeder, incubator.NEXT_SESSION), "Only a completed native session can advance");
        String prefix = incubator.SESSION_NUMBER + "." + finished;
        ensure(hasObjVar(unit, prefix + incubator.POINTS_SPENT_POS_TEMP_SLIDER) &&
            hasObjVar(unit, prefix + incubator.POINTS_SPENT_POS_NUTRIENT_SLIDER), "The station has no recorded gauges");
        int next = getIntObjVar(breeder, incubator.NEXT_SESSION);
        ensure(next > 0, "Missing next session time");
        String[] data = Arrays.copyOf(old, finished + 1);
        data[0] = owner;
        data[finished] = finished + ":" + incubator.getTemperatureGaugePosition(unit, finished) + ":" +
            incubator.getNutrientGaugePosition(unit, finished) + ":" + next + ":" + tag(nativeOutcome);
        write(rule, unit, "batch", data);
        return new Session(data[finished]);
    }

    public static Session[] sessions(String id, obj_id unit, obj_id breeder, long batch) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M133");
        station(rule, unit, breeder);
        String[] row = previous(rule, unit, "batch");
        if (row.length == 0) return new Session[0];
        ensure(row[0].equals(oid(breeder) + ":" + batch), "Different incubation batch");
        Session[] result = new Session[row.length-1];
        for (int i=0; i<result.length; ++i) result[i] = new Session(row[i+1]);
        return result;
    }

    /** Eligibility is a read. Only the stock incubation action advances the session counter. */
    public static boolean canContinue(String id, obj_id unit, obj_id breeder, long batch, int requested)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M133");
        station(rule, unit, breeder);
        String[] old = previous(rule, unit, "batch");
        if (old.length != 0 && !old[0].equals(oid(breeder) + ":" + batch))
            return old.length == incubator.SESSIONS_TO_HATCH && batch > exactLong(old[0].split(":")[1]) &&
                requested == 1 && incubator.getCurrentSessionNumber(unit) == 1 && incubator.isSessionEligible(breeder);
        Session[] rows = sessions(id, unit, breeder, batch);
        return batch > 0 && requested == rows.length + 1 && requested < incubator.SESSIONS_TO_HATCH &&
            requested == incubator.getCurrentSessionNumber(unit) && incubator.isSessionEligible(breeder) &&
            (rows.length == 0 || getGameTime() >= rows[rows.length-1].nextEligible);
    }
}
