package script.library;

import java.util.HashSet;
import java.util.Set;
import script.combat_engine;
import script.dictionary;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Player and item actions. Entry IDs come exclusively from trusted server bindings. */
public final class outpost_items extends outpost_items_support
{
    private outpost_items() {}

    private static final String RECIPE_TABLE = "datatables/tcg/combine_item.iff";

    private static boolean completed(obj_id player, String quest, int event) throws InterruptedException
    {
        int registered = groundquests.getQuestIdFromString(quest);
        if (registered == groundquests.INVALID_QUEST || event != registered)
            return false;
        // Bind to the canonical quest as well as its event number. A renamed
        // or re-used record must never turn into an unrelated character award.
        String name = questGetQuestName(registered);
        requireState(quest.equals(name) || ("quest/" + quest).equals(name),
            "The recorded quest no longer matches the approved award.");
        return questIsQuestComplete(registered, player);
    }

    // Only a single permanent character bit can be settled here. It is both
    // the output and the receipt. There is no second write to a source item.
    private static boolean recognize(obj_id player, String slot, boolean title)
    {
        requireState(getCollectionSlotMaxValue(slot) == 0 && isCollectionSlotATitle(slot) == title,
            "The approved collection slot is unavailable or has changed type.");
        long current = getCollectionSlotValue(player, slot);
        if (current == 1 && hasCompletedCollectionSlot(player, slot))
            return false;
        requireState(current == 0 && hasCompletedCollectionSlotPrereq(player, slot),
            "The collection prerequisites are incomplete.");
        requireState(modifyCollectionSlotValue(player, slot, 1) &&
            getCollectionSlotValue(player, slot) == 1 && hasCompletedCollectionSlot(player, slot),
            "Collection credit is unconfirmed. Check the existing slot before retrying.");
        return true;
    }

    /** Call from OnQuestCompleted with the engine's exact quest CRC. */
    public static boolean grant(String id, obj_id player, int event) throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.grant/1");
        actor(player);
        requireState(pinned(player, rule, GRANT), "This title is not assigned to the character.");
        exact(rule, "scope", "character");
        exact(rule, "consume", "keep");
        exact(rule, "fallback", "read-existing-slot");
        exact(rule, "entitlementId", rule.value("reward"));
        requireState(rule.integer("limit") == 1, "This title requires a single permanent award.");
        if (!completed(player, rule.value("eligibility"), event))
            return false;
        return recognize(player, rule.value("reward"), true);
    }

    private static boolean usablePiece(obj_id player, obj_id bag, obj_id item, String recipe) throws InterruptedException
    {
        return here(item) && same(bag, getContainedBy(item)) && same(player, utils.getContainingPlayer(item)) &&
            !isInSecureTrade(item) && utils.isItemNoDrop(item) &&
            hasScript(item, "systems.tcg.tcg_combine_tcg_items_generic") &&
            recipe.equals(binding(item, "tcg.setName")) && "true".equals(binding(item, "combine"));
    }

    /** A recognition action on the first piece. Never invoke the native deed exchange here. */
    public static boolean assembly(String id, obj_id player, obj_id first) throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.assembly/1");
        installed(first, rule);
        obj_id bag = directInventory(player, first);
        exact(rule, "states", "uncombined");
        exact(rule, "consumption", "keep-all");
        exact(rule, "recovery", "read-existing-slot");
        String recipe = rule.value("recipe");
        String[] templates = rule.list("slots");
        requireState(templates.length == 4 && rule.list("products").length == 1,
            "Only four-piece collections with one recognition slot are supported.");
        matchingTemplate(first, templates[0]);
        String[] sets = dataTableGetStringColumn(RECIPE_TABLE, "setNames");
        requireState(sets != null, "The server recipe table is unavailable.");
        int row = -1;
        for (int i = 0; i < sets.length; ++i)
            if (recipe.equals(sets[i]))
            {
                requireState(row < 0, "The server has more than one row for this recipe.");
                row = i;
            }
        requireState(row >= 0, "The approved recipe is missing from the server.");
        obj_id[] items = getContents(bag);
        requireState(items != null, "The inventory is unavailable.");
        Set<String> distinct = new HashSet<>();
        Set<obj_id> held = new HashSet<>();
        for (int i = 0; i < templates.length; ++i)
        {
            String template = templates[i];
            requireState(distinct.add(template) &&
                template.equals(dataTableGetString(RECIPE_TABLE, row, "template_" + (i + 1))),
                "The recipe’s part order or template has changed.");
            obj_id candidate = null;
            for (obj_id item : items)
            {
                if (!here(item) || !template.equals(getTemplateName(item)) || !usablePiece(player, bag, item, recipe))
                    continue;
                requireState(candidate == null, "Move duplicate eligible pieces out of direct inventory.");
                candidate = item;
            }
            requireState(candidate != null && (i != 0 || same(candidate, first)) && held.add(candidate),
                "Keep one distinct, uncombined, bound piece per slot in direct inventory.");
        }
        for (obj_id item : held)
            requireState(usablePiece(player, bag, item, recipe), "A collection piece has changed.");
        return recognize(player, rule.value("products"), false);
    }

    /** Use the live controller and both links. This never creates or stores a pet. */
    public static void companion(String id, obj_id player, obj_id device) throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.companion/1");
        installed(device, rule);
        peaceful(player);
        matchingTemplate(device, rule.value("device"));
        exact(rule, "role", "familiar");
        exact(rule, "activities", "follow");
        exact(rule, "lifecycle", "native");
        exact(rule, "attachments", "none");
        obj_id pad = utils.getDatapad(player);
        requireState(here(pad) && same(pad, getContainedBy(device)) && same(player, getContainedBy(pad)) &&
            !isInSecureTrade(device) && rule.integer("limit") == pet_lib.MAX_FAMILIAR_PETS,
            "Use your own active familiar’s control device.");
        obj_id pet = callable.getCallable(player, callable.CALLABLE_TYPE_FAMILIAR);
        requireState(here(pet) && same(pet, callable.getCDCallable(device)) &&
            same(device, callable.getCallableCD(pet)) && same(player, getMaster(pet)) &&
            pet_lib.getPetType(pet, device) == pet_lib.PET_TYPE_FAMILIAR &&
            !isDead(pet) && !isIncapacitated(pet) && !combat.isInCombat(pet),
            "A linked, active familiar outside combat is required.");
        withinReach(player, pet);
        requireState(rule.value("species").equals(getCreatureName(pet)) && rule.value("rig").equals(getAppearance(pet)),
            "The familiar’s species or appearance has changed.");
        pet_lib.petFollow(pet, player);
    }

    /** The normal equip path owns restrictions, modifiers and removal. Never evict gear. */
    public static void equipment(String id, obj_id player, obj_id item) throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.equipment/1");
        installed(item, rule);
        peaceful(player);
        directInventory(player, item);
        matchingTemplate(item, rule.value("family"));
        selected(rule, "bodies", getTemplateName(player));
        exact(rule, "channels", "native");
        exact(rule, "layer", "equipment");
        exact(rule, "sockets", "none");
        exact(rule, "removal", "native");
        for (String skill : rule.list("skills"))
            requireState(hasSkill(player, skill), "Training required by this wearable is missing.");
        String slot = rule.value("slots");
        obj_id link = getBioLink(item);
        requireState(link == null || (same(player, link) && !same(link, utils.OBJ_ID_BIO_LINK_PENDING)),
            "Resolve this item's biological link through its normal equipment action.");
        if (static_item.isStaticItem(item))
        {
            dictionary master = static_item.getMasterItemDictionary(item);
            requireState(master != null && rule.value("family").equals(master.getString("template_name")) &&
                static_item.canEquip(player, item), "Check the item's installed template, skill and level requirements.");
        }
        requireState(isGameObjectTypeOf(item, GOT_clothing) && getSkillModSockets(item) == 0 &&
            !isIdValid(getObjectInSlot(player, slot)) &&
            hasCertificationsForItem(player, item) && canEquipWearable(player, item),
            "Use clothing with no available sockets, an empty compatible slot and the required certification.");
        requireState(equip(item, player, slot) && same(item, getObjectInSlot(player, slot)),
            "The server could not confirm the equipped item. Check your equipment.");
    }

    private static void checkBenefit(Entry rule, obj_id player, String name, String effect, int crc)
        throws InterruptedException
    {
        combat_engine.buff_data row = combat_engine.getBuffData(crc);
        requireState(row != null && name.equals(row.buffName) && effect.equals(row.effect1Param) &&
            row.effect1Value == rule.integer("amount") && row.duration * 1000.0d == rule.number("duration") &&
            rule.value("stackGroup").equals(row.buffGroup1) && row.buffGroup1Crc != 0 &&
            empty(row.buffGroup2) && empty(row.blockGroup) && row.maxStacks <= 1 &&
            empty(row.effect2Param) && empty(row.effect3Param) && empty(row.effect4Param) && empty(row.effect5Param) &&
            empty(row.callback) && row.debuff == 0 && row.buffState == buff.STATE_NONE &&
            row.visible == 1 && row.isCelestial == 0 && !buff.isGroupBuff(crc) &&
            row.playerRemovable == 1 && row.dispellPlayer == 1 && row.removeOnDeath == 1,
            "The installed benefit differs from its approved effect, duration or removal rules.");
        int[] displaced = buff._getDiscardedBuffs(player, crc);
        requireState((displaced == null || displaced.length == 0) && !buff.hasBuff(player, crc) &&
            buff.getBuffOnTargetFromGroup(player, row.buffGroup1Crc) == 0 && buff.canApplyBuff(player, crc),
            "The benefit conflicts with an active effect or cannot be applied.");
    }

    // No item charge, refresh or stacking. Keep a guard separate from normal
    // buff expiration. A crash or uncertain apply leaves the award blocked.
    public static boolean benefit(String id, obj_id player, int event) throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.benefit/1");
        actor(player);
        requireState(pinned(player, rule, BENEFIT), "This benefit is not assigned to the character.");
        String subject = rule.value("subject");
        requireState(subject.startsWith("character:"), "A character quest is required.");
        if (!completed(player, subject.substring("character:".length()), event))
            return false;
        exact(rule, "stack", "exclusive");
        exact(rule, "dispel", "player-and-death");
        requireState(rule.integer("cost") == 0 && rule.integer("cooldown") == 0 &&
            rule.integer("duration") > 0 && rule.integer("duration") % 1000 == 0,
            "Only a free single award using the installed duration is supported.");
        String key = ROOT + "questBenefit.q" + Integer.toHexString(event);
        if (hasObjVar(player, key))
        {
            String prior = getStringObjVar(player, key);
            // Rebinding a quest never grants a second use. The retained digest
            // identifies the exact earlier rule for operator reconciliation.
            requireState(prior != null && prior.matches("issued[.][0-9a-f]{64}"),
                "A previous award needs operator reconciliation.");
            return false;
        }
        String[] stat = rule.value("stat").split(":", -1);
        requireState(stat.length == 2, "The approved buff and effect are required.");
        int crc = getStringCrc(stat[0]);
        checkBenefit(rule, player, stat[0], stat[1], crc);
        String pending = "pending." + rule.fingerprint, issued = "issued." + rule.fingerprint;
        requireState(setObjVar(player, key, pending) && pending.equals(getStringObjVar(player, key)),
            "The benefit could not be reserved.");
        requireState(buff.applyBuff(player, crc) && buff.hasBuff(player, crc) &&
            setObjVar(player, key, issued) && issued.equals(getStringObjVar(player, key)),
            "The award is unconfirmed. Have the operator reconcile the pending record.");
        return true;
    }
}
