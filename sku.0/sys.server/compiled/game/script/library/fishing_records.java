package script.library;

import script.dictionary;
import script.location;
import script.obj_id;
import script.string_id;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Lifetime records. The same row layout is used on the angler and the galaxy master. */
public class fishing_records extends script.base_script
{
    public static final String BEST = "fishing.best.";
    private static final int LENGTH = 0, NAME = 1, PLACE = 2, TIME = 3, BAIT = 4, HOLDER = 5, ORDER = 6;
    private static final String HOLDERS = "datatables/fishing/fish/record_holders.iff";
    private static final String DIALOG = "utterance/fishing_record";
    private static final String SEQUENCE = "fishing.recordSequence";
    private static final String ELUSIVE_PROGRESS = "elusive_fish.real_catch_progress";

    public static void submit(obj_id angler, obj_id fish, String pair) throws InterruptedException
    {
        listen(angler);
        location loc = fishing.getFishCaughtLocation(fish);
        obj_id bait = minigame.getBait(utils.getObjIdScriptVar(angler, minigame.SCRIPTVAR_POLE));
        String name = fishing.getFishCatcher(fish);
        String[] row = {
            Float.toString(fishing.getFishLength(fish)), name == null ? angler.toString() : name,
            (int)loc.x + ", " + (int)loc.z, Integer.toString(fishing.getFishCaughtTime(fish)),
            isIdValid(bait) ? getEncodedName(bait) : "-", angler.toString(), "0"
        };
        if (beats(row, getStringArrayObjVar(angler, BEST + pair)))
        {
            setObjVar(angler, BEST + pair, row);
        }
        dictionary request = new dictionary();
        request.put("pair", pair);
        request.put("row", row);
        request.put("fish", fish);
        request.put("galaxy", getClusterName());
        fishing_leaderboard.addCatch(request, angler, fish);
        sendRecord(angler, request);
    }

    public static void sendRecord(obj_id angler, dictionary request) throws InterruptedException
    {
        obj_id master = fishing.getMasterFishingObject();
        if (isIdValid(master))
        {
            messageTo(master, "handleFishingRecord", request, 0, true);
        }
        else
        {
            // A new master registers after the controller's 120 + 20 second startup.
            if (request.containsKey("retry"))
            {
                CustomerServiceLog("fishing", "No fishing master for " + angler + " catch " + request.getObjId("fish"));
                return;
            }
            request.put("retry", true);
            messageTo(angler, "retryFishingRecord", request, 150, true);
        }
    }

    // Compare the unrounded length. The latest catch wins a tie, even across planets.
    private static boolean beats(String[] row, String[] old)
    {
        if (old == null)
        {
            return true;
        }
        int cmp = Float.compare(Float.parseFloat(row[LENGTH]), Float.parseFloat(old[LENGTH]));
        if (cmp != 0)
        {
            return cmp > 0;
        }
        int time = Integer.parseInt(row[TIME]);
        int before = Integer.parseInt(old[TIME]);
        return time > before || (time == before && Integer.parseInt(row[ORDER]) >= Integer.parseInt(old[ORDER]));
    }

    public static void accept(obj_id master, dictionary request) throws InterruptedException
    {
        String pair = request.getString("pair");
        String[] row = request.getStringArray("row");
        // Only real catches reach the master. Use the same serialized order for odds and reservation.
        int prior = getIntObjVar(master, ELUSIVE_PROGRESS);
        // Records queued before the update already made their one roll.
        boolean rolled = request.containsKey("elusive") ? request.getBoolean("elusive") : fishing.rollElusive(prior);
        boolean claimed = rolled && fishing.claimElusive(master, pair, request.getObjId("fish"), row[NAME],
                obj_id.getObjId(Long.parseLong(row[HOLDER])), row[LENGTH], row[PLACE], row[TIME]);
        if (claimed || prior < fishing.ELUSIVE_PROGRESS_CAP)
        {
            setObjVar(master, ELUSIVE_PROGRESS, claimed ? 0 : prior + 1);
        }
        if (!hasObjVar(master, BEST + pair))
        {
            seed(master);
        }
        String[] old = getStringArrayObjVar(master, BEST + pair);
        int sequence = getIntObjVar(master, SEQUENCE) + 1;
        row[ORDER] = Integer.toString(sequence);
        if (beats(row, old) && setObjVar(master, BEST + pair, row))
        {
            setObjVar(master, SEQUENCE, sequence);
            messageTo(request.getObjId("fish"), "handleRecordFish", request, 0, true);
            if (old != null && !old[HOLDER].equals(row[HOLDER]) && !"0".equals(old[HOLDER]))
            {
                title(old, pair, sequence, false);
            }
            title(row, pair, sequence, true);
            if (old != null && "0".equals(old[HOLDER]))
            {
                dictionary comm = new dictionary();
                comm.put("speaker", old[NAME]);
                messageTo(obj_id.getObjId(Long.parseLong(row[HOLDER])), "handleFishingComm", comm, 0, true);
            }
        }
    }

    // fishing.player detaches when the cast ends. Replies can arrive afterwards.
    public static void listen(obj_id player) throws InterruptedException
    {
        if (!hasScript(player, "fishing.angler"))
        {
            attachScript(player, "fishing.angler");
        }
    }

    public static void requestGalaxy(obj_id player, String pair) throws InterruptedException
    {
        listen(player);
        dictionary request = new dictionary();
        request.put("viewer", player);
        request.put("pair", pair);
        messageTo(fishing.getMasterFishingObject(), "handleReadFishingRecords", request, 0, false);
    }

    public static dictionary records(obj_id owner) throws InterruptedException
    {
        dictionary entries = new dictionary();
        for (String key : dataTableGetStringColumn(fishing.ELUSIVE_FISH_TABLE, "fish"))
        {
            String[] row = getStringArrayObjVar(owner, BEST + key);
            if (row != null)
            {
                entries.put(key, row);
            }
        }
        return entries;
    }

    public static void showPersonal(obj_id player, obj_id target) throws InterruptedException
    {
        if (isIdValid(target) && isPlayer(target))
        {
            show(player, records(target), "", getPlayerFullName(target));
        }
    }

    private static String[] display(String pair, String[] row, String label)
    {
        int split = pair.indexOf('_');
        String type = pair.substring(0, split);
        String planet = pair.substring(split + 1);
        if (row == null)
        {
            return new String[] {label, type, planet, "-", "-", "-", "-", "-"};
        }
        int stamp = Integer.parseInt(row[TIME]);
        String name = "0".equals(row[HOLDER]) ? getString(new string_id(DIALOG, row[NAME])) : row[NAME];
        return new String[] {label, type, planet, row[LENGTH] + "m", name, row[PLACE],
                stamp == 0 ? "-" : getCalendarTimeStringGMT(stamp), row[BAIT]};
    }

    public static void show(obj_id viewer, dictionary entries, String pair, String personal) throws InterruptedException
    {
        boolean single = pair != null && !pair.isEmpty();
        Map<String, String> winners = personal == null ? leaders(entries) : null;
        ArrayList<String[]> rows = new ArrayList<>();
        for (String key : dataTableGetStringColumn(fishing.ELUSIVE_FISH_TABLE, "fish"))
        {
            if (single && !key.equals(pair))
            {
                continue;
            }
            String[] row = entries.getStringArray(key);
            String[] shown = display(key, row, personal == null ? "Galaxy" : "Personal");
            if (winners != null && winners.containsValue(key))
            {
                shown[4] += "*";
            }
            rows.add(shown);
            if (single)
            {
                rows.add(display(key, getStringArrayObjVar(viewer, BEST + key), "Personal"));
            }
        }
        String[] columns = {"Best", "Type", "Planet", "Length", "Angler", "Location", "Time (GMT)", "Bait"};
        String[] types = {"text", "text", "text", "text", "text", "text", "text", "text"};
        sui.table(viewer, viewer, sui.OK_ONLY, "@fishing:mnu_fishing_record", "noHandler",
                personal == null ? getClusterName() : personal, columns, types, rows.toArray(new String[0][]), true, true);
    }

    private static void title(String[] row, String pair, int sequence, boolean grant) throws InterruptedException
    {
        dictionary change = new dictionary();
        change.put("pair", pair);
        change.put("sequence", sequence);
        change.put("grant", grant);
        change.put("galaxy", getClusterName());
        messageTo(obj_id.getObjId(Long.parseLong(row[HOLDER])), "handleFishingTitle", change, 0, true);
    }

    private static Map<String, String> leaders(dictionary entries) throws InterruptedException
    {
        Map<String, String> best = new HashMap<>();
        for (String key : dataTableGetStringColumn(fishing.ELUSIVE_FISH_TABLE, "fish"))
        {
            String[] row = entries.getStringArray(key);
            if (row == null || "0".equals(row[HOLDER]))
            {
                continue;
            }
            String species = key.substring(0, key.indexOf('_'));
            String previous = best.get(species);
            if (previous == null || beats(row, entries.getStringArray(previous)))
            {
                best.put(species, key);
            }
        }
        return best;
    }

    // Volatile readiness distinguishes a confirmed empty snapshot from old
    // object variables left on disk while the fishing controller starts up.
    public static final String TRAVEL_SNAPSHOT = "fishing.travelSnapshot";

    // Snapshot the record and ELUSIVE contributions for the guild/city travel registry.
    // Use the guild roster because the holders need not be online on this server.
    public static void refreshTravel(obj_id master) throws InterruptedException
    {
        refreshTravel(master, 0);
    }

    public static void refreshTravel(obj_id master, int weeklyEnd) throws InterruptedException
    {
        utils.removeScriptVar(master, TRAVEL_SNAPSHOT);
        int now = getCalendarTime();
        dictionary entries = records(master);
        Map<obj_id, Integer> holders = new HashMap<>();
        int cutoff = now - 90 * 86400;
        for (String key : leaders(entries).values())
        {
            obj_id player = obj_id.getObjId(Long.parseLong(entries.getStringArray(key)[HOLDER]));
            if (getPlayerLastLoginTime(player) >= cutoff)
            {
                holders.put(player, holders.getOrDefault(player, 0) + 1);
            }
        }
        // Each ELUSIVE list appearance is a permanent point while its angler keeps logging in.
        // Queued updates can arrive late. Use the latest elapsed Thursday for ELUSIVE
        // eligibility, but keep restart and manual samples relative to the current time.
        int end = fishing_leaderboard.lastBoundary(now);
        boolean weekly = weeklyEnd > 0 && weeklyEnd <= end;
        if (weekly)
            cutoff = end - 90 * 86400;
        int appearances = getIntObjVar(master, fishing.OBJVAR_ELUSIVE_FISH_LEADERBOARD_COUNT_TOTAL);
        for (int i = 0; i < appearances; ++i)
        {
            // A delayed callback can see catches made after Thursday's cutoff.
            if (weekly && utils.getIntScriptVar(master, fishing.SCRIPTVAR_ELUSIVE_CAUGHT + i) > end)
                continue;
            obj_id player = fishing.getElusiveHolder(master, i);
            if (!isIdValid(player))
                continue;
            // A post-cutoff login neither qualifies an expired angler early nor
            // erases a qualifying login in the 90 days through Thursday.
            int login = weekly ? getPlayerLastLoginAtWeeklyClose(player, end) : getPlayerLastLoginTime(player);
            if (login >= cutoff)
            {
                holders.put(player, holders.getOrDefault(player, 0) + 1);
            }
        }
        int total = 0;
        for (int count : holders.values())
        {
            total += count;
        }
        int[] cities = new int[total], guilds = new int[total];
        int index = 0;
        Map<obj_id, Integer> mayorCities = null;
        for (obj_id player : holders.keySet())
        {
            int cityId = getCitizenOfCityId(player);
            // Match the waypoint registry when a mayor has no ordinary citizen row.
            if (cityId <= 0)
            {
                if (mayorCities == null)
                {
                    int[] cityIds = getAllCityIds();
                    if (cityIds == null)
                        return;
                    mayorCities = new HashMap<>();
                    for (int id : cityIds)
                    {
                        obj_id mayor = cityGetLeader(id);
                        if (holders.containsKey(mayor))
                            mayorCities.putIfAbsent(mayor, id);
                    }
                }
                cityId = mayorCities.getOrDefault(player, 0);
            }
            for (int i = 0; i < holders.get(player); ++i)
            {
                cities[index++] = cityId;
            }
        }
        index = 0;
        int[] ids = getAllGuildIds();
        if (ids == null)
            return;
        if (!holders.isEmpty())
        {
            for (int id : ids)
            {
                if (holders.isEmpty())
                {
                    break;
                }
                obj_id[] members = guildGetMemberIds(id);
                if (members == null)
                    return;
                for (obj_id member : members)
                {
                    if (holders.containsKey(member) && guildGetMemberPermissions(id, member) != guild.GUILD_PERMISSIONS_NONE)
                    {
                        int count = holders.remove(member);
                        for (int i = 0; i < count; ++i)
                        {
                            guilds[index++] = id;
                        }
                    }
                }
            }
        }
        // Clear the old supply rather than depend on storing an empty array.
        if (total == 0)
        {
            removeObjVar(master, "fishing.travel.city");
            removeObjVar(master, "fishing.travel.guild");
            if (hasObjVar(master, "fishing.travel.city") || hasObjVar(master, "fishing.travel.guild"))
                return;
        }
        else if (!setObjVar(master, "fishing.travel.city", cities) ||
                !setObjVar(master, "fishing.travel.guild", guilds))
            return;
        dictionary snapshot = new dictionary();
        snapshot.put("end", end);
        snapshot.put("count", total);
        utils.setScriptVar(master, TRAVEL_SNAPSHOT, snapshot);
    }

    public static int points(obj_id master, String group, int id) throws InterruptedException
    {
        int[] awarded = getIntArrayObjVar(master, "fishing.travel." + group);
        int count = 0;
        if (id > 0 && awarded != null)
        {
            for (int recipient : awarded)
            {
                if (recipient == id)
                {
                    ++count;
                }
            }
        }
        return count;
    }

    // Assign each speaker once per galaxy. Keep their original keys after players take over.
    public static void seed(obj_id master) throws InterruptedException
    {
        String[] pairs = dataTableGetStringColumn(fishing.ELUSIVE_FISH_TABLE, "fish");
        ArrayList<String> pool = new ArrayList<>(Arrays.asList(dataTableGetStringColumn(HOLDERS, "speaker")));
        String origin = "fishing.originalHolder.";
        for (String pair : pairs)
        {
            if (hasObjVar(master, origin + pair))
            {
                pool.remove(getStringObjVar(master, origin + pair));
            }
        }
        for (String pair : pairs)
        {
            if (hasObjVar(master, BEST + pair))
            {
                continue;
            }
            dictionary template = dataTableGetRow(minigame.TBL_TEMPLATE, pair);
            if (template == null || pool.isEmpty())
            {
                LOG("fishing", "Cannot seed missing fishing record " + pair);
                continue;
            }
            String speaker = getStringObjVar(master, origin + pair);
            if (speaker == null || speaker.isEmpty())
            {
                speaker = pool.remove(rand(0, pool.size() - 1));
                setObjVar(master, origin + pair, speaker);
            }
            String[] row = {Float.toString(minigame.rollFishLength(template)), speaker, "-", "0", "-", "0", "0"};
            setObjVar(master, BEST + pair, row);
        }
    }

    public static void sendComm(obj_id angler, String speaker) throws InterruptedException
    {
        String portrait = dataTableGetString(HOLDERS, speaker, "portrait");
        // The Comm client separates consecutive localized prose packages with a newline.
        String text = packOutOfBandProsePackage(null, prose.getPackage(new string_id(DIALOG, speaker)));
        text = packOutOfBandProsePackage(text, prose.getPackage(new string_id(DIALOG, speaker + "_d")));
        _commPlayers(angler, portrait, new obj_id[] {angler}, text, false);
    }
}
