package script.library;

import script.dictionary;
import script.location;
import script.obj_id;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Lifetime records. The same row layout is used on the angler and the galaxy master. */
public class fishing_records extends script.base_script
{
    public static final String BEST = "fishing.best.";
    private static final int LENGTH = 0, NAME = 1, PLACE = 2, TIME = 3, BAIT = 4, HOLDER = 5, ORDER = 6;
    private static final String SEQUENCE = "fishing.recordSequence";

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
        request.put("elusive", fishing.rollElusive());
        request.put("galaxy", getClusterName());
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
        if (request.getBoolean("elusive"))
        {
            fishing.claimElusive(master, pair, request.getObjId("fish"), row[NAME],
                    obj_id.getObjId(Long.parseLong(row[HOLDER])), row[LENGTH], row[PLACE], row[TIME]);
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
        return new String[] {label, type, planet, row[LENGTH] + "m", row[NAME], row[PLACE],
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

    // Snapshot just the record contribution for the guild/city travel registry.
    // Use the guild roster because the holders need not be online on this server.
    public static void refreshTravel(obj_id master) throws InterruptedException
    {
        dictionary entries = records(master);
        Map<obj_id, Integer> holders = new HashMap<>();
        int cutoff = getCalendarTime() - 90 * 86400;
        for (String key : leaders(entries).values())
        {
            obj_id player = obj_id.getObjId(Long.parseLong(entries.getStringArray(key)[HOLDER]));
            if (getPlayerLastLoginTime(player) >= cutoff)
            {
                holders.put(player, holders.getOrDefault(player, 0) + 1);
            }
        }
        int[] cities = new int[7], guilds = new int[7];
        int index = 0;
        for (obj_id player : holders.keySet())
        {
            int cityId = getCitizenOfCityId(player);
            for (int i = 0; i < holders.get(player); ++i)
            {
                cities[index++] = cityId;
            }
        }
        index = 0;
        int[] ids = getAllGuildIds();
        if (ids != null)
        {
            for (int id : ids)
            {
                if (holders.isEmpty())
                {
                    break;
                }
                obj_id[] members = guildGetMemberIds(id);
                if (members == null)
                {
                    continue;
                }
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
        setObjVar(master, "fishing.travel.city", cities);
        setObjVar(master, "fishing.travel.guild", guilds);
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
}
