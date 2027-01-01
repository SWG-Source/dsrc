package script.library;

import script.dictionary;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_personal_builds.Session;

/** Tie one stock incubation window to one player, station, DNA core and stage.
 * Stock code alone consumes enzymes, advances the station and creates an egg. */
public final class outpost_personal_incubator extends outpost_personal
{
    private outpost_personal_incubator() {}
    private static final String SELECTOR = "outpost.personalBatch";
    private static final String OFFER = "outpost.incubation.offer";
    private static final String TICKET = "outpostIncubation";
    private static final String REVIEW = "This incubator needs review before the next session.";

    private static Entry active(obj_id unit) throws InterruptedException
    {
        ensure(hasObjVar(unit,SELECTOR), "Incubation recording disabled");
        Entry rule = outpost_extension.require(getStringObjVar(unit,SELECTOR),"M133");
        ensure(hosted(rule,unit).string("station").equals(oid(unit)), "Different station");
        return rule;
    }

    private static obj_id sample(obj_id unit, obj_id player) throws InterruptedException
    {
        playerHere(player);
        ensure(incubator.validateActiveUser(unit,player) && beast_lib.isBeastMaster(player) &&
            utils.isInHouseCellSpace(unit) && player_structure.isAdmin(getTopMostContainer(unit),player) &&
            sameCell(getLocation(player),getLocation(unit)), "Return to your incubator");
        obj_id core = incubator.getStationDnaInInventory(unit);
        ensure(liveObject(core) && sameId(core,getObjIdObjVar(unit,incubator.STATION_DNA_ID)) &&
            utils.isNestedWithin(core,unit), "Check the incubator DNA");
        return core;
    }

    private static long batch(Entry rule, obj_id unit, obj_id breeder, obj_id dna, int requested)
        throws InterruptedException
    {
        ensure(!hasObjVar(unit,key(rule,"pending")), "An earlier incubation update is unsettled");
        String[] identity = previous(rule,unit,"identity");
        if (identity.length == 0)
        {
            ensure(requested == 1 && previous(rule,unit,"batch").length == 0,
                "Enroll a station before the first session");
            return 1L;
        }
        ensure(identity.length == 3, "Incomplete incubator identity");
        long sequence = exactLong(identity[0]);
        ensure(sequence > 0 && sequence < Long.MAX_VALUE, "Incubation sequence exhausted");
        if ("closed".equals(identity[1]))
        {
            ensure(requested == 1, "The next sample must begin at the first stage");
            return sequence + 1;
        }
        ensure(identity[1].equals(oid(breeder)) && identity[2].equals(oid(dna)), "Different breeder or sample");
        return sequence;
    }

    /** The stock UI can resume only the most recently confirmed gauges. */
    public static int[] resume(obj_id unit, obj_id breeder, int stage) throws InterruptedException
    {
        try
        {
            Entry rule = active(unit);
            utils.removeScriptVar(unit,OFFER);
            obj_id dna = sample(unit,breeder);
            long serial = batch(rule,unit,breeder,dna,stage);
            ensure(outpost_personal_builds.canContinue(rule.id,unit,breeder,serial,stage), "Session not eligible");
            int[] values = {incubator.getTemperatureGaugePosition(unit,stage),
                incubator.getNutrientGaugePosition(unit,stage)};
            if (stage > 1)
            {
                Session last = outpost_personal_builds.sessions(rule.id,unit,breeder,serial)[stage-2];
                values[0] = last.temperature;
                values[1] = last.nutrients;
            }
            String[] receipt = {rule.id,rule.fingerprint,oid(breeder),oid(dna),Long.toString(serial),Integer.toString(stage)};
            ensure(utils.setScriptVar(unit,OFFER,receipt), "Cannot open this session");
            return values;
        }
        catch (IllegalArgumentException unavailable)
        {
            sendSystemMessage(breeder,"Check your sample and the next eligible time before reopening this session.",null);
            return null;
        }
    }

    /** Carry the original offer through the normal asynchronous station callback. */
    public static boolean submitted(obj_id unit, obj_id player, dictionary update) throws InterruptedException
    {
        if (!hasObjVar(unit,SELECTOR)) return true;
        if (!utils.hasScriptVar(unit,OFFER)) return false;
        String[] offer = utils.getStringArrayScriptVar(unit,OFFER);
        if (offer == null || offer.length != 6 || !oid(player).equals(offer[2]) ||
            !utils.removeScriptVar(unit,OFFER)) return false;
        update.put(TICKET,String.join(":",offer));
        return true;
    }

    /** Re-evaluate immediately before stock consumption. A persisted pending
     * marker survives a crash or interrupted update and blocks another spend. */
    public static boolean reserve(obj_id unit, obj_id player, dictionary update, int stage, obj_id[] inputs)
        throws InterruptedException
    {
        if (!hasObjVar(unit,SELECTOR)) return !update.containsKey(TICKET);
        try
        {
            Entry rule = active(unit);
            obj_id dna = sample(unit,player);
            long serial = batch(rule,unit,player,dna,stage);
            String offered = String.join(":",rule.id,rule.fingerprint,oid(player),oid(dna),
                Long.toString(serial),Integer.toString(stage));
            ensure(update.isString(TICKET) && offered.equals(update.getString(TICKET)) &&
                outpost_personal_builds.canContinue(rule.id,unit,player,serial,stage), "Stale incubation window");
            java.util.Set<obj_id> distinct = new java.util.HashSet<>();
            for (obj_id input : inputs)
                if (isIdValid(input))
                    ensure(liveObject(input) && utils.isNestedWithin(input,player) && distinct.add(input),
                        "A selected enzyme is unavailable");
            write(rule,unit,"pending",Long.toString(serial),oid(player),oid(dna),
                Integer.toString(stage),Integer.toString(incubator.getStationPowerAmount(unit)));
            return true;
        }
        catch (IllegalArgumentException unavailable)
        {
            sendSystemMessage(player,"This session changed. Reopen the incubator before using any enzymes.",null);
            return false;
        }
    }

    /** Only before the first stock side effect, if the separate lineage claim failed. */
    public static void notStarted(obj_id unit) throws InterruptedException
    {
        if (hasObjVar(unit,SELECTOR)) removeObjVar(unit,key(active(unit),"pending"));
    }

    public static void finished(obj_id unit, obj_id player, int stage, int template, int hue,
        boolean committed) throws InterruptedException
    {
        if (!hasObjVar(unit,SELECTOR)) return;
        try
        {
            Entry rule = active(unit);
            String[] p = previous(rule,unit,"pending");
            ensure(committed && p.length == 5 && p[1].equals(oid(player)) && p[2].equals(oid(sample(unit,player))) &&
                p[3].equals(Integer.toString(stage)) && incubator.getStationPowerAmount(unit) ==
                    Integer.parseInt(p[4])-incubator.POWER_PER_SESSION, "Unconfirmed session or power");
            String outcome = "creature_" + Integer.toUnsignedString(template) + "_" + Integer.toUnsignedString(hue);
            Session result = outpost_personal_builds.recordSession(rule.id,unit,player,exactLong(p[0]),stage,outcome);
            write(rule,unit,"identity",p[0],p[1],p[2]);
            removeObjVar(unit,key(rule,"pending"));
            sendSystemMessage(player,description(result),null);
        }
        catch (IllegalArgumentException unavailable) { sendSystemMessage(player,REVIEW,null); }
    }

    private static String description(Session last) throws InterruptedException
    {
        int remaining = Math.max(0,last.nextEligible-getGameTime());
        return "Confirmed session " + last.stage + "   Temperature " + last.temperature +
            "   Nutrients " + last.nutrients + "   " + (remaining == 0 ? "Ready" :
            "Eligible in " + ((remaining + 59L) / 60L) + " min");
    }

    /** Read-only details for the active breeder, including while a session is cooling down. */
    public static void status(String id, obj_id unit, obj_id player) throws InterruptedException
    {
        Entry approved = outpost_extension.require(id,"M133");
        ensure(active(unit) == approved, "Different enrollment");
        if (!hasObjVar(unit,SELECTOR) || !incubator.validateActiveUser(unit,player)) return;
        try
        {
            Entry rule = active(unit);
            String[] identity = previous(rule,unit,"identity");
            if (hasObjVar(unit,key(rule,"pending"))) sendSystemMessage(player,REVIEW,null);
            else if (identity.length == 3 && identity[1].equals(oid(player)))
            {
                Session[] saved = outpost_personal_builds.sessions(rule.id,unit,player,exactLong(identity[0]));
                ensure(saved.length > 0, "Missing saved session");
                sendSystemMessage(player,description(saved[saved.length-1]),null);
            }
            else sendSystemMessage(player,"No confirmed sessions for this batch yet.",null);
        }
        catch (IllegalArgumentException unavailable) { sendSystemMessage(player,REVIEW,null); }
    }

    public static boolean mayCollect(obj_id unit, obj_id player) throws InterruptedException
    {
        if (!hasObjVar(unit,SELECTOR)) return true;
        try
        {
            Entry rule = active(unit);
            long serial = batch(rule,unit,player,sample(unit,player),incubator.SESSIONS_TO_HATCH);
            Session[] saved = outpost_personal_builds.sessions(rule.id,unit,player,serial);
            return saved.length == incubator.SESSIONS_TO_HATCH-1 &&
                getGameTime() >= saved[saved.length-1].nextEligible && incubator.isIncubationComplete(unit,player);
        }
        catch (IllegalArgumentException unavailable) { return false; }
    }

    public static boolean mayCleanse(obj_id unit) throws InterruptedException
    {
        try { return !hasObjVar(unit,key(active(unit),"pending")); }
        catch (IllegalArgumentException unavailable) { return false; }
    }

    /** Only after native cleanup has succeeded or the stock egg left the station.
     * An interrupted consumption must be reconciled before this transition. */
    public static void cleansed(obj_id unit) throws InterruptedException
    {
        if (!hasObjVar(unit,SELECTOR)) return;
        try
        {
            Entry rule = active(unit);
            if (!mayCleanse(unit)) return;
            utils.removeScriptVar(unit,OFFER);
            String[] identity = previous(rule,unit,"identity");
            if (identity.length != 3 || "closed".equals(identity[1])) return;
            write(rule,unit,"identity",identity[0],"closed",identity[2]);
            removeObjVar(unit,key(rule,"batch"));
        }
        catch (IllegalArgumentException unavailable) { /* Preserve the record for an operator. */ }
    }
}
