package script.library;

import script.draft_schematic;
import script.location;
import script.obj_id;
import script.string_id;
import script.library.outpost_release.Entry;

/** Live production, survey, exchange and appointment checks. */
public final class outpost_systems_trade extends outpost_systems
{
    private outpost_systems_trade() {}

    private static String label(string_id key)
    {
        return key == null ? null : key.getTable() + ":" + key.getAsciiId();
    }

    private static boolean resourceSlots(draft_schematic.slot[] slots, String[] rules)
    {
        if (slots == null || slots.length != rules.length || slots.length == 0)
            return false;
        for (int i = 0; i < slots.length; ++i)
        {
            draft_schematic.slot slot = slots[i];
            String[] input = parts(rules[i], "=", 2);
            String[] recipe = parts(input[1], "\\*", 2);
            if (slot == null || !input[0].equals(label(slot.name))
                || slot.ingredientType != draft_schematic.IT_resourceClass
                || !recipe[0].equals(slot.ingredientName) || slot.amountRequired < 1
                || slot.amountRequired != Integer.parseInt(recipe[1]) || slot.ingredients == null
                || slot.ingredients.length != 1) // craftinglib does not support amalgams
                return false;
            draft_schematic.simple_ingredient ingredient = slot.ingredients[0];
            if (ingredient == null || ingredient.count != slot.amountRequired || !isIdValid(ingredient.ingredient)
                || !isResourceDerivedFrom(ingredient.ingredient, slot.ingredientName))
                return false;
        }
        return true;
    }

    private static boolean experimentLimits(draft_schematic.attribute[] attributes, String[] rules)
    {
        if (attributes == null || attributes.length != rules.length || rules.length == 0)
            return false;
        for (String rule : rules)
        {
            String[] pair = parts(rule, "=", 2);
            String[] bounds = parts(pair[1], "\\.\\.", 2);
            float low = Float.parseFloat(bounds[0]);
            float high = Float.parseFloat(bounds[1]);
            boolean found = false;
            for (draft_schematic.attribute a : attributes)
            {
                if (a == null || !pair[0].equals(label(a.name)))
                    continue;
                if (found || !Float.isFinite(low) || !Float.isFinite(high)
                    || Math.min(a.minValue, a.maxValue) != low || Math.max(a.minValue, a.maxValue) != high
                    || !(a.currentValue >= low && a.currentValue <= high)
                    || !(a.resourceMaxValue >= low && a.resourceMaxValue <= high))
                    return false;
                found = true;
            }
            if (!found)
                return false;
        }
        return true;
    }

    /** Call from the manufacturing schematic's authority before accepting a batch. */
    public static boolean schematic(String id, obj_id crafter, obj_id batch, int requested, int revision)
        throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.schematic/1");
        return playerHere(crafter) && matchesBatch(e, crafter, batch, getCraftingStation(crafter), requested, revision);
    }

    /** Inspect a completed schematic at a targeted station. This cannot authorize production. */
    public static boolean inspectBatch(String id, obj_id crafter, obj_id batch, int revision)
        throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.schematic/1");
        return playerHere(crafter) && runsOn(batch)
            && matchesBatch(e, crafter, batch, getTarget(crafter), getSchematicItemCount(batch), revision);
    }

    private static boolean matchesBatch(Entry e, obj_id crafter, obj_id batch, obj_id station, int requested,
        int revision) throws InterruptedException
    {
        if (!runsOn(batch) || !playerHere(crafter) || requested <= 0 || revision != e.integer("revision")
            || !exact(e, "quality", "engine") || !utils.isNestedWithin(batch, crafter)
            || !exact(e, "schematic", getDraftSchematic(batch)) || !hasSchematic(crafter, e.value("schematic"))
            || !exact(e, "output", getTemplateCreatedFromSchematic(e.value("schematic"))))
            return false;
        if (!nearby(crafter, station, INTERACTION) || !exact(e, "station", getTemplateName(station)))
            return false;
        for (String skill : e.list("skills"))
            if (!hasSkill(crafter, skill))
                return false;
        int remaining = getSchematicItemCount(batch);
        draft_schematic data = getSchematicData(batch);
        return requested <= remaining && remaining <= e.integer("uses") && data != null
            && resourceSlots(data.getSlots(), e.list("inputs"))
            && experimentLimits(data.getExperimentalAttribs(), e.list("experiments"));
    }

    /** An additional gate on an already configured stock survey tool. No deposit is fabricated. */
    public static boolean survey(String id, obj_id player, obj_id tool) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.resource/1");
        if (!runsOn(tool) || !playerHere(player) || isSpaceScene() || !isInWorldCell(player)
            || !hasScript(tool, "item.survey_tool.survey_tool_script") || !utils.isNestedWithin(tool, player)
            || !player.equals(getTopMostContainer(player)) || !exact(e, "extraction", "engine")
            || !exact(e, "depletion", "engine") || !atRegion(player, e.list("regions")))
            return false;
        location here = getLocation(player);
        if (!exact(e, "world", here.area) || "dungeon1".equals(here.area) || "adventure1".equals(here.area)
            || isWaterInRect(here.x - 1, here.z - 1, here.x + 1, here.z + 1))
            return false;
        String type = e.value("survey");
        String skill = resource.getSkillModForClass(type);
        int index = getIntObjVar(tool, resource.VAR_SETTINGS_INDEX);
        if (!type.equals(getStringObjVar(tool, resource.VAR_SURVEY_CLASS)) || skill == null || skill.isEmpty()
            || !player.equals(getObjIdObjVar(tool, resource.VAR_SETTINGS_PLAYER))
            || !hasObjVar(tool, resource.VAR_SETTINGS_INDEX) || index < 0
            || index > getSkillStatMod(player, "surveying") / 20)
            return false;
        obj_id spawn = obj_id.getObjId(e.number("epoch"));
        if (!isIdValid(spawn) || !isResourceDerivedFrom(spawn, type)
            || !isResourceDerivedFrom(spawn, e.value("resource")))
            return false;
        float density = getResourceEfficiency(spawn, here);
        if (!Float.isFinite(density) || density <= 0)
            return false;
        for (String rule : e.list("stats"))
        {
            String[] pair = parts(rule, "=", 2);
            String[] bounds = parts(pair[1], "\\.\\.", 2);
            int actual = getResourceAttribute(spawn, pair[0]);
            if (actual < 0 || actual < Integer.parseInt(bounds[0]) || actual > Integer.parseInt(bounds[1]))
                return false;
        }
        return requestResourceListForSurvey(player, tool, type);
    }

    private static final String QUOTE = "outpost.systems.exchange";

    private static boolean sale(Entry e, obj_id listing, obj_id seller, obj_id buyer) throws InterruptedException
    {
        if (!runsOn(listing) || !exact(e, "stock", identity(listing)) || !exact(e, "ledger", "secure-trade")
            || !exact(e, "fee", "none") || !exact(e, "refund", "no-debit")
            || !playerHere(seller) || !nearby(buyer, seller, INTERACTION) || buyer.equals(seller)
            || !canTrade(listing) || isInSecureTrade(listing) || getContainerType(listing) != 0
            || isGameObjectTypeOf(getGameObjectType(listing), GOT_resource_container))
            return false;
        obj_id inventory = utils.getInventoryContainer(seller);
        int amount = getCount(listing);
        return live(inventory) && inventory.equals(getContainedBy(listing)) && amount >= 0 && amount <= 1;
    }

    /** Immutable terms to present to the two parties. The listing itself owns the revision. */
    public static final class Quote
    {
        public final obj_id listing, seller, buyer;
        public final String currency = "credits";
        public final String template;
        public final int price, count;
        public final long revision, expires;
        public final boolean acknowledged;

        private Quote(obj_id item, String[] terms)
        {
            listing = item;
            seller = obj_id.getObjId(Long.parseLong(terms[0]));
            buyer = obj_id.getObjId(Long.parseLong(terms[1]));
            price = Integer.parseInt(terms[2]);
            revision = Long.parseLong(terms[3]);
            expires = Long.parseLong(terms[4]);
            acknowledged = "acknowledged".equals(terms[5]);
            template = terms[6];
            count = Integer.parseInt(terms[7]);
        }
    }

    private static String[] terms(Entry e, obj_id listing)
    {
        String[] fields = read(listing, QUOTE, e);
        if (fields.length != 0 && (fields.length != 8 || Long.parseLong(fields[3]) < 1
            || Integer.parseInt(fields[2]) < 0 || !contains(new String[]{"offered", "acknowledged", "cancelled"}, fields[5])))
            throw new IllegalStateException("Malformed item quote");
        return fields;
    }

    /** Called only upon the authenticated seller's own confirmation. */
    public static Quote offer(String id, obj_id listing, obj_id seller, obj_id buyer, String currency, int price)
        throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.economy/1");
        if (price < 0 || !"credits".equals(currency) || !sale(e, listing, seller, buyer))
            return null;
        String[] old = terms(e, listing);
        long revision = old.length == 0 ? 1L : Math.addExact(Long.parseLong(old[3]), 1L);
        long expiry = Math.addExact(clock(), e.number("expires"));
        String template = getTemplateName(listing);
        if (template == null || template.isEmpty())
            return null;
        String[] fields = {identity(seller), identity(buyer), Integer.toString(price),
            Long.toString(revision), Long.toString(expiry), "offered", template, Integer.toString(getCount(listing))};
        save(listing, QUOTE, e, fields);
        return new Quote(listing, fields);
    }

    public static boolean cancelOffer(String id, obj_id listing, obj_id seller, long revision)
        throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.economy/1");
        if (!runsOn(listing) || !exact(e, "stock", identity(listing)) || !playerHere(seller))
            return false;
        String[] fields = terms(e, listing);
        if (fields.length == 0 || !identity(seller).equals(fields[0]) || revision != Long.parseLong(fields[3]))
            return false;
        fields[5] = "cancelled";
        save(listing, QUOTE, e, fields);
        return true;
    }

    /** Server-only readback for the current holder's price dialog. */
    public static Quote currentOffer(String id, obj_id listing, obj_id seller) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.economy/1");
        if (!runsOn(listing) || !exact(e, "stock", identity(listing)) || !playerHere(seller))
            return null;
        obj_id inventory = utils.getInventoryContainer(seller);
        if (!live(inventory) || !inventory.equals(getContainedBy(listing)))
            return null;
        String[] fields = terms(e, listing);
        if (fields.length == 0 || "cancelled".equals(fields[5]))
            return null;
        Quote quote = new Quote(listing, fields);
        return seller.equals(quote.seller) && quote.expires > clock()
            && quote.count == getCount(listing) && quote.template.equals(getTemplateName(listing)) ? quote : null;
    }

    /** Called on buyer confirmation. Records agreement only. Never moves credits or inventory. */
    public static Quote economy(String id, obj_id listing, obj_id seller, obj_id buyer, String currency,
        int price, long revision) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.economy/1");
        if (price < 0 || !"credits".equals(currency) || !sale(e, listing, seller, buyer))
            return null;
        String[] fields = terms(e, listing);
        if (fields.length == 0 || "cancelled".equals(fields[5]))
            return null;
        Quote quote = new Quote(listing, fields);
        if (!seller.equals(quote.seller) || !buyer.equals(quote.buyer) || price != quote.price
            || quote.count != getCount(listing) || !quote.template.equals(getTemplateName(listing))
            || revision != quote.revision || clock() >= quote.expires || getTotalMoney(buyer) < price)
            return null;
        if (!quote.acknowledged)
        {
            fields[5] = "acknowledged";
            save(listing, QUOTE, e, fields);
        }
        return new Quote(listing, fields);
    }

    private static final String APPOINTMENT = "outpost.systems.curation";

    private static boolean hall(int cityId, obj_id facility)
    {
        return runsOn(facility) && cityExists(cityId) && facility.equals(cityGetCityHall(cityId));
    }

    /** Only revoke here. The city's stock transfer handler alone updates ownership and permissions. */
    public static void retireCurator(String id, obj_id facility, obj_id outgoing)
    {
        Entry e = outpost_release.require(id, "galaxy.organization/1");
        int cityId = e.integer("organization");
        if (!hall(cityId, facility) || !hasObjVar(facility, APPOINTMENT))
            return;
        String[] term = read(facility, APPOINTMENT, e);
        if (term.length != 5 || "0".equals(term[3]))
            return;
        obj_id leader = cityGetLeader(cityId);
        obj_id owner = getOwner(facility);
        // Even a delayed transfer must retire its outgoing term if that mayor later returned.
        if ((isIdValid(outgoing) && term[0].equals(identity(outgoing)))
            || (isIdValid(leader) && !term[0].equals(identity(leader)))
            || (isIdValid(owner) && !term[0].equals(identity(owner))))
        {
            term[3] = "0";
            save(facility, APPOINTMENT, e, term);
        }
    }

    private static boolean inRoom(obj_id citizen, obj_id hall, String zone)
    {
        if (!playerHere(citizen) || zone == null || zone.isEmpty())
            return false;
        location here = getLocation(citizen);
        return here != null && isIdValid(here.cell) && here.cell.equals(getCellId(hall, zone));
    }

    /** A mayor and citizen must be present in the selected hall room. Expiry is server UTC seconds. */
    public static boolean appoint(String id, obj_id facility, obj_id mayor, obj_id citizen, String zone,
        String role, String permission, int until, String succession) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.organization/1");
        int cityId = e.integer("organization");
        if (!hall(cityId, facility) || !inRoom(mayor, facility, zone) || !inRoom(citizen, facility, zone)
            || !mayor.equals(cityGetLeader(cityId)) || !mayor.equals(getOwner(facility)) || mayor.equals(citizen)
            || !city.isCitizenOfCity(citizen, cityId) || city.isCityBanned(citizen, cityId) || !"curator".equals(role)
            || !"arrange-exhibit".equals(permission) || !"revoke".equals(succession) || until * 1000L <= clock())
            return false;
        retireCurator(id, facility, null);
        String[] previous = read(facility, APPOINTMENT, e);
        if (previous.length != 0 && (previous.length != 5
            || (previous[0].equals(identity(mayor)) && Long.parseLong(previous[3]) > clock())))
            return false;
        long term = previous.length == 0 ? 1L : Math.addExact(Long.parseLong(previous[4]), 1L);
        save(facility, APPOINTMENT, e, identity(mayor), identity(citizen), zone,
            Long.toString(until * 1000L), Long.toString(term));
        return true;
    }

    public static boolean revoke(String id, obj_id facility, obj_id mayor, long term)
    {
        Entry e = outpost_release.require(id, "galaxy.organization/1");
        int cityId = e.integer("organization");
        if (!hall(cityId, facility) || !playerHere(mayor) || !mayor.equals(cityGetLeader(cityId))
            || !mayor.equals(getOwner(facility)))
            return false;
        String[] state = read(facility, APPOINTMENT, e);
        if (state.length != 5 || !identity(mayor).equals(state[0]) || !inRoom(mayor, facility, state[2])
            || term != Long.parseLong(state[4]) || clock() >= Long.parseLong(state[3]))
            return false;
        state[3] = "0";
        save(facility, APPOINTMENT, e, state);
        return true;
    }

    /** The mayor can retrieve the current term even when the appointee is offline. */
    public static long appointmentTerm(String id, obj_id facility, obj_id mayor)
    {
        Entry e = outpost_release.require(id, "galaxy.organization/1");
        int cityId = e.integer("organization");
        if (!hall(cityId, facility) || !playerHere(mayor) || !mayor.equals(cityGetLeader(cityId))
            || !mayor.equals(getOwner(facility)))
            return 0;
        retireCurator(id, facility, null);
        String[] state = read(facility, APPOINTMENT, e);
        return state.length == 5 && inRoom(mayor, facility, state[2]) && clock() < Long.parseLong(state[3])
            ? Long.parseLong(state[4]) : 0;
    }

    /** Returns the live term for a narrowly scoped curator UI, or zero. */
    public static long curatorTerm(String id, obj_id facility, obj_id citizen, String zone) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.organization/1");
        int cityId = e.integer("organization");
        if (!hall(cityId, facility) || !inRoom(citizen, facility, zone) || !city.isCitizenOfCity(citizen, cityId)
            || city.isCityBanned(citizen, cityId))
            return 0;
        retireCurator(id, facility, null);
        String[] state = read(facility, APPOINTMENT, e);
        obj_id mayor = cityGetLeader(cityId);
        if (state.length != 5 || !isIdValid(mayor) || !mayor.equals(getOwner(facility)) || !state[0].equals(identity(mayor))
            || !state[1].equals(identity(citizen)) || !state[2].equals(zone) || clock() >= Long.parseLong(state[3]))
            return 0;
        return Long.parseLong(state[4]);
    }

    /** The exhibit's own script must also allow this operation on this specific object. */
    public static boolean organization(String id, obj_id facility, obj_id citizen, obj_id exhibit,
        String zone, String role, String permission, long term) throws InterruptedException
    {
        outpost_release.require(id, "galaxy.organization/1");
        return term > 0 && "curator".equals(role) && "arrange-exhibit".equals(permission)
            && term == curatorTerm(id, facility, citizen, zone) && nearby(citizen, exhibit, INTERACTION)
            && !isMob(exhibit) && !isInSecureTrade(exhibit) && facility.equals(getOwner(exhibit));
    }
}
