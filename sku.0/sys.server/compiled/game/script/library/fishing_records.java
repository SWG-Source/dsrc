package script.library;

import script.dictionary;
import script.location;
import script.obj_id;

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
        String[] old = getStringArrayObjVar(master, BEST + pair);
        int sequence = getIntObjVar(master, SEQUENCE) + 1;
        row[ORDER] = Integer.toString(sequence);
        if (beats(row, old) && setObjVar(master, BEST + pair, row))
        {
            setObjVar(master, SEQUENCE, sequence);
        }
    }

    // fishing.player detaches when the cast ends. Replies can arrive afterwards.
    private static void listen(obj_id player) throws InterruptedException
    {
        if (!hasScript(player, "fishing.angler"))
        {
            attachScript(player, "fishing.angler");
        }
    }
}
