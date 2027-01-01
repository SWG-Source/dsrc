package script.library;

import java.util.Arrays;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Native station, egg and control-device handoffs for M134. No player packet
 * selects an entry, a specimen, a receipt or the result of a session. */
public final class outpost_ledger_incubation extends outpost_ledger
{
    private outpost_ledger_incubation() {}

    private static final String SELECTOR = "outpost.ledgerIncubation";
    private static final String ACTIVE = "outpost.lineageBatch";
    private static final String PROOF = "outpost.lineageOrigin";
    private static final String HOLD = "outpost.lineageKeeper";

    static boolean selected(obj_id station)
    {
        return hasObjVar(station, SELECTOR) || hasObjVar(station, ACTIVE);
    }

    private static Book book(obj_id station) throws InterruptedException
    {
        String id = binding(station, SELECTOR);
        Entry rule = outpost_extension.require(id, "M134");
        need("object/tangible/crafting/station/incubator_station.iff".equals(getTemplateName(station)) &&
            hasScript(station, "systems.beast.base_incubator") &&
            (!hasObjVar(station, ACTIVE) || id.equals(binding(station, ACTIVE))),
            "Restore the original incubation station and its signed scope.");
        Book b = new Book(rule, station);
        b.issuance();
        need(!hasObjVar(station, ACTIVE) || !b.is("empty"), "Recover the original station receipt.");
        return b;
    }

    private static void tellBreeder(obj_id player, String message) throws InterruptedException
    {
        if (here(player) && isPlayer(player)) sendSystemMessage(player, message, null);
    }

    private static void breeder(obj_id station, obj_id player) throws InterruptedException
    {
        withinReach(player, station);
        need(incubator.validateActiveUser(station, player) && beast_lib.isBeastMaster(player) &&
            utils.isInHouseCellSpace(station) && player_structure.isAdmin(getTopMostContainer(station), player),
            "Return to your active incubator.");
    }

    /** The stock cleanser destroys the first item in the station. Keep even
     * interrupted captures safe from automatic cleanup and owner changes. */
    public static boolean mayCleanse(obj_id station) throws InterruptedException
    {
        if (!selected(station)) return true;
        if (hasObjVar(station, ACTIVE)) return false;
        try
        {
            String id = getStringObjVar(station, SELECTOR);
            Entry rule = outpost_extension.require(id, "M134");
            return !hasObjVar(station, "outpost.ledger." + rule.value("scope"));
        }
        catch (IllegalArgumentException | IllegalStateException invalid) { return false; }
    }

    // If the previous callback was interrupted after the stock advance, its
    // exact session and all consumed specimens are still independently checked.
    private static Book recover(obj_id station) throws InterruptedException
    {
        Book b = book(station);
        if (b.is("mixing") && incubator.getCurrentSessionNumber(station) == b.count("session") + 1)
        {
            outpost_ledger_goods.finishIncubation(b.entry.id, station, station, b.version, false);
            b = book(station);
        }
        return b;
    }

    /** Zero keeps stock behavior. Only a positive capture may consume slots. */
    public static long capture(obj_id station, obj_id player, obj_id[] enzymes) throws InterruptedException
    {
        if (!selected(station)) return 0;
        try
        {
            breeder(station, player);
            need(incubator.isSessionEligible(player), "Wait for the current incubation cooldown.");
            Book b = recover(station);
            Receipt recorded = outpost_ledger_goods.beginIncubation(b.entry.id, station, station, player, enzymes, b.version);
            if (!hasObjVar(station, ACTIVE))
                need(setObjVar(station, ACTIVE, b.entry.id), "Could not reserve this station.");
            need(b.entry.id.equals(binding(station, ACTIVE)), "Another attempt holds the station.");
            return recorded.revision;
        }
        catch (IllegalArgumentException | IllegalStateException invalid)
        {
            tellBreeder(player, "Incubation paused. Check the original sample, four approved enzyme slots, colors and station approval.");
            return -1;
        }
    }

    public static void advance(obj_id station, obj_id player, long revision, boolean updated) throws InterruptedException
    {
        try
        {
            Book b = book(station);
            need(updated && b.owns("breeder", player), "Confirm the original session advance.");
            outpost_ledger_goods.finishIncubation(b.entry.id, station, station, revision, false);
        }
        catch (IllegalArgumentException | IllegalStateException invalid)
        {
            tellBreeder(player, "The session needs confirmation. Keep the same station and sample. Do not replace consumed enzymes.");
        }
    }

    /** Check the native mutation result before the irreversible DNA removal. */
    public static boolean convert(obj_id station, obj_id player, obj_id dna) throws InterruptedException
    {
        if (!selected(station)) return true;
        try
        {
            breeder(station, player);
            need(incubator.isIncubationComplete(station, player) &&
                (!hasObjVar(station, "outpost.personalBatch") || outpost_personal_incubator.mayCleanse(station)),
                "Finish the confirmed native batch first.");
            Book b = recover(station);
            b.phase("incubated");
            local(dna);
            need(b.owns("sample", dna) && b.owns("breeder", player) && b.owns("station", station) &&
                b.entry.id.equals(binding(station, ACTIVE)) &&
                b.count("completed") == incubator.SESSIONS_TO_HATCH - 1 &&
                incubator.getCurrentSessionNumber(station) == incubator.SESSIONS_TO_HATCH &&
                same(dna, incubator.getStationDnaInInventory(station)) &&
                b.count("dna") == incubator.getDnaCreatureTemplate(dna) &&
                b.value("parentType").equals(incubator.getDnaParentCreature(dna)) &&
                b.value("parentType").equals(getStringObjVar(station, incubator.STATION_DNA_CREATURE)),
                "The original parent, breeder or incubation is unresolved.");
            String species = incubator.getCreatureTypeFromHashTemplate(station);
            int type = incubator.getHashType(species);
            script.dictionary row = utils.dataTableGetRow(beast_lib.BEASTS_TABLE, species);
            need(type != 0 && species.equals(incubator.convertHashTypeToString(type)) &&
                row != null && b.terms.value("beast").equals(beast_lib.INTANGIBLE_TEMPLATE_PREFIX + row.getString("template")),
                "The native result does not match the approved beast.");
            b.put("species", type);
            b.save("converting");
            return true;
        }
        catch (IllegalArgumentException | IllegalStateException | IndexOutOfBoundsException invalid)
        {
            tellBreeder(player, "Keep the original DNA. Verify the completed sessions and the approved species against the station result.");
            return false;
        }
    }

    /** Only an explicit refusal with the original intact DNA permits retry. */
    public static void refused(obj_id station, obj_id player, obj_id dna) throws InterruptedException
    {
        if (!selected(station)) return;
        try
        {
            Book b = book(station);
            b.phase("converting");
            local(dna);
            need(b.owns("sample", dna) && b.owns("breeder", player) && same(station, getContainedBy(dna)),
                "Verify the original sample before retrying.");
            b.drop("species");
            b.save("incubated");
        }
        catch (IllegalArgumentException | IllegalStateException invalid)
        {
            tellBreeder(player, "The DNA removal was not confirmed. Leave the station intact for review.");
        }
    }

    /** Creation precedes the stock egg script's delayed initializeEgg call. */
    public static boolean created(obj_id station, obj_id player, obj_id egg) throws InterruptedException
    {
        if (!selected(station)) return true;
        try
        {
            Book b = book(station);
            b.phase("converting");
            need(b.owns("breeder", player) && here(egg) && same(station, getContainedBy(egg)) &&
                b.terms.value("egg").equals(getTemplateName(egg)) && !enrolled(egg), "Keep the original egg.");
            b.put("allocation", egg);
            b.save("allocated");
            String[] proof = proof(b);
            need(setObjVar(egg, PROOF, proof) && Arrays.equals(proof, getStringArrayObjVar(egg, PROOF)),
                "Unable to mark the allocated egg.");
            return true;
        }
        catch (IllegalArgumentException | IllegalStateException invalid)
        {
            tellBreeder(player, "The original egg needs inspection. Leave it in this station.");
            return false;
        }
    }

    private static String[] proof(Book b)
    {
        return new String[]{b.entry.id, b.value("station"), b.value("allocation"), b.value("origin")};
    }

    private static void verifyEgg(Book b, obj_id egg)
    {
        need(b.owns("allocation", egg) && Arrays.equals(proof(b), getStringArrayObjVar(egg, PROOF)),
            "This is not the original allocated egg.");
    }

    /** Seal at the station's native transfer gate, after all egg fields exist.
     * Repeating a rejected move can only verify the same sealed copy. */
    public static boolean release(obj_id station, obj_id player, obj_id egg) throws InterruptedException
    {
        if (!selected(station)) return !enrolled(egg);
        try
        {
            Book b = book(station);
            b.phase("allocated", "sealing", "sealed");
            breeder(station, player);
            verifyEgg(b, egg);
            need(b.owns("breeder", player) &&
                incubator.isReadyToRetrieveEgg(station) && hasObjVar(station, incubator.OBJVAR_EGG_CREATED) &&
                same(station, getContainedBy(egg)), "Wait for the original breeder and initialized egg.");
            outpost_ledger_goods.sealLineage(b.entry.id, station, station, egg);
            book(station).carryLineage(egg);
            return true;
        }
        catch (IllegalArgumentException | IllegalStateException invalid)
        {
            tellBreeder(player, "Only the breeder can collect the completed, verified egg. Leave it here until initialization and approval are confirmed.");
            return false;
        }
    }

    /** Retire the temporary station copy only after the native movement event.
     * The unchanged full receipt travels with the egg through ordinary trades. */
    public static void departed(obj_id station, obj_id egg) throws InterruptedException
    {
        if (!selected(station)) return;
        try
        {
            Book b = book(station);
            b.phase("sealed");
            verifyEgg(b, egg);
            need(isIdValid(getContainedBy(egg)) && !same(station, getContainedBy(egg)) &&
                Arrays.equals(proof(b), getStringArrayObjVar(egg, outpost_ledger_goods.GENE)),
                "The registered egg must have left the station.");
            b.carryLineage(egg);
            removeObjVar(station, b.key);
            if (!hasObjVar(station, b.key)) removeObjVar(station, ACTIVE);
        }
        catch (IllegalArgumentException | IllegalStateException invalid)
        {
            tellBreeder(incubator.getIncubatorActiveUser(station), "The original transfer record needs review before this station can be reused.");
        }
    }

    public static boolean held(obj_id egg) { return hasObjVar(egg, HOLD); }
    public static boolean enrolled(obj_id egg)
    {
        return hasObjVar(egg, outpost_ledger_goods.GENE) || hasObjVar(egg, PROOF) || held(egg);
    }

    /** The stock initialization message is transient. Resume a lost message
     * only for an untouched egg on its original station. Never reroll a result. */
    public static boolean mayInitialize(obj_id egg)
    {
        if (!enrolled(egg)) return true;
        if (held(egg) || hasObjVar(egg, outpost_ledger_goods.GENE) ||
            hasObjVar(egg, beast_lib.OBJVAR_BEAST_TYPE) || hasObjVar(egg, beast_lib.OBJVAR_BEAST_HUE)) return false;
        String[] proof = getStringArrayObjVar(egg, PROOF);
        obj_id station = getContainedBy(egg);
        if (proof == null || proof.length != 4 || !here(station) || !same(getSelf(), egg) ||
            !code(station).equals(proof[1]) || !code(egg).equals(proof[2])) return false;
        try
        {
            Entry rule = outpost_extension.require(proof[0], "M134");
            return rule.id.equals(binding(station, SELECTOR)) && rule.id.equals(binding(station, ACTIVE)) &&
                rule.fingerprint.equals(proof[3]) && peer(rule, station);
        }
        catch (IllegalArgumentException | IllegalStateException invalid) { return false; }
    }

    static void hold(obj_id egg, obj_id player)
    {
        String keeper = code(player);
        if (!held(egg)) need(setObjVar(egg, HOLD, keeper), "Could not reserve the original egg.");
        need(keeper.equals(binding(egg, HOLD)), "Only the original hatch request can finish.");
    }

    /** Only an unopened, individually identified egg may take the next
     * operator-approved host pin. Keep the original journal and its template,
     * color, bonuses and parent intact even when the new recipe differs. */
    private static void successor(Entry rule, obj_id egg, String[] proof)
    {
        if (rule.fingerprint.equals(proof[3])) return;
        outpost_extension.approvedMigration(rule, proof[3]);
        String scope = rule.value("scope");
        String name = "outpost.extensions." + scope;
        String pin = name + ".pin";
        String installed = binding(egg, pin);
        need(rule.id.equals(binding(egg, name + ".entry")), "The egg belongs to another entry.");
        if (rule.fingerprint.equals(installed)) return;
        String key = "outpost.ledger." + scope;
        String[] data = getStringArrayObjVar(egg, key);
        need(proof[3].equals(installed) && !held(egg) && data != null && data.length > 13 && data.length <= 512 &&
            "ledger1".equals(data[0]) && outpost_release.galaxy().equals(data[1]) && proof[2].equals(data[2]) &&
            scope.equals(data[3]) && rule.id.equals(data[4]) && "M134".equals(data[5]) &&
            rule.value("binding").equals(data[6]) && (long)Integer.parseInt(data[7]) + 1 == rule.integer("revision") &&
            installed.equals(data[8]) && "sealed".equals(data[12]),
            "Use the signed successor of this sealed egg.");
        java.util.List<String> rows = Arrays.asList(data).subList(13, data.length);
        need(rows.contains("allocation=" + proof[2]) && rows.contains("egg=" + proof[2]) &&
            rows.contains("station=" + proof[1]) && rows.contains("origin=" + installed) &&
            rows.contains("eggType=" + getTemplateName(egg)) &&
            rows.contains("parentType=" + getStringObjVar(egg, beast_lib.OBJVAR_BEAST_PARENT)) &&
            rows.contains("type=" + getIntObjVar(egg, beast_lib.OBJVAR_BEAST_TYPE)) &&
            rows.contains("hue=" + getIntObjVar(egg, beast_lib.OBJVAR_BEAST_HUE)),
            "Reconcile this egg with its original station, species and hue.");
        need(Arrays.equals(data, getStringArrayObjVar(egg, key)) && installed.equals(binding(egg, pin)) &&
            setObjVar(egg, pin, rule.fingerprint) && peer(rule, egg),
            "The successor could not confirm this egg.");
    }

    public static boolean hatch(obj_id egg, obj_id player) throws InterruptedException
    {
        try
        {
            local(egg);
            directInventory(player, egg);
            String[] proof = getStringArrayObjVar(egg, PROOF);
            need(same(egg, getSelf()) && beast_lib.isBeastMaster(player) && !incubator.isEggMountFlagged(egg) &&
                proof != null && proof.length == 4 && code(egg).equals(proof[2]) &&
                Arrays.equals(proof, getStringArrayObjVar(egg, outpost_ledger_goods.GENE)), "Missing original egg proof.");
            Entry rule = outpost_extension.require(proof[0], "M134");
            successor(rule, egg, proof);
            Book b = new Book(rule, egg);
            verifyEgg(b, egg);
            need(b.owns("egg", egg) && b.has("sample"), "Missing original sample.");
            Receipt result = outpost_ledger_goods.hatchLineage(rule.id, egg, player, egg);
            if (!"hatched".equals(result.state)) return false;
            tellBreeder(player, "Your beast device has the original parent, color and traits from incubation revision " +
                result.approvalRevision + ".");
            return true;
        }
        catch (IllegalArgumentException | IllegalStateException invalid)
        {
            tellBreeder(player, held(egg)
                ? "An existing hatch needs confirmation. Keep this egg and its device together. Contact the operator if the same request cannot finish."
                : "Use your main inventory and make room in your datapad. Check Beast Master training and the original lineage approval.");
            return false;
        }
    }
}
