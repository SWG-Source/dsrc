package script.event.endgame;

import script.dictionary;
import script.library.holiday;
import script.library.prose;
import script.library.utils;
import script.obj_id;
import script.string_id;

import java.util.UUID;

public class theed_arrival extends script.base_script
{
    private static final String MARKER = "endgame.theedArrival.marker";
    private static final String SENT = "endgame.theedArrival.sent";
    private static final String PENDING = "endgame.theedArrival.pending";
    private static final String PORTRAIT = "object/mobile/dressed_stormtrooper_m.iff";

    private static boolean current(dictionary params)
    {
        String replay = theed_battle.currentReplay();
        return replay != null && params != null && replay.equals(params.getString("replay"));
    }

    // A successful Imperial deployment watches for an audience on its normal marker update.
    // Retaining the deployment through combat loss never creates another arrival.
    public static void watch(obj_id marker, String replay) throws InterruptedException
    {
        if (replay == null || !replay.equals(theed_battle.currentReplay()))
        {
            return;
        }
        obj_id state = holiday.getEndgameStateObject();
        if (hasObjVar(state, SENT) || (hasObjVar(state, MARKER) && !marker.equals(getObjIdObjVar(state, MARKER))))
        {
            return;
        }
        dictionary params = new dictionary();
        params.put("marker", marker);
        params.put("replay", replay);
        messageTo(state, "theedArrivalWatch", params, 0, false);
    }

    // Serialize the four markers on the replay authority. The probe must run back on Naboo.
    public static void selectMarker(obj_id state, dictionary params) throws InterruptedException
    {
        if (!state.equals(holiday.getEndgameStateObject()) || !current(params) || hasObjVar(state, SENT))
        {
            return;
        }
        obj_id marker = params.getObjId("marker");
        if (!isIdValid(marker))
        {
            return;
        }
        if (!hasObjVar(state, MARKER))
        {
            setObjVar(state, MARKER, marker);
        }
        if (marker.equals(getObjIdObjVar(state, MARKER)))
        {
            params.put("batch", UUID.randomUUID().toString());
            messageTo(marker, "theedArrivalScan", params, 0, false);
        }
    }

    public static void scan(obj_id marker, String replay, dictionary params) throws InterruptedException
    {
        if (current(params) && params.getString("replay").equals(replay) && marker.equals(params.getObjId("marker")))
        {
            // One snapshot across game servers, including pilots and passengers in cells.
            messageToPlayersOnPlanet("theedArrivalAudience", params, 0, null, -1, false);
        }
    }

    public static void respond(obj_id player, dictionary params) throws InterruptedException
    {
        if (current(params) && params.getString("batch") != null
                && !params.getString("replay").equals(utils.getStringScriptVar(player, SENT))
                && theed_battle.isRecipient(player))
        {
            utils.setScriptVar(player, PENDING, params.getString("batch"));
            params.put("player", player);
            messageTo(holiday.getEndgameStateObject(), "theedArrivalReady", params, 0, false);
        }
    }

    // Commit the first nonempty snapshot before sending. Empty snapshots reserve nothing.
    public static void accept(obj_id state, dictionary params) throws InterruptedException
    {
        if (!state.equals(holiday.getEndgameStateObject()) || !current(params) || !hasObjVar(state, MARKER)
                || !getObjIdObjVar(state, MARKER).equals(params.getObjId("marker")))
        {
            return;
        }
        String batch = params.getString("batch");
        obj_id player = params.getObjId("player");
        if (batch == null || !isIdValid(player))
        {
            return;
        }
        if (!hasObjVar(state, SENT))
        {
            setObjVar(state, SENT, batch);
        }
        if (batch.equals(getStringObjVar(state, SENT)))
        {
            messageTo(player, "theedArrivalComm", params, 0, false);
        }
    }

    public static void deliver(obj_id player, dictionary params) throws InterruptedException
    {
        if (!current(params) || !player.equals(params.getObjId("player"))
                || !utils.hasScriptVar(player, PENDING)
                || !utils.getStringScriptVar(player, PENDING).equals(params.getString("batch")))
        {
            return;
        }
        utils.removeScriptVar(player, PENDING);
        if (theed_battle.isRecipient(player))
        {
            // The dismissible panel adds its own single Comm line to chat.
            utils.setScriptVar(player, SENT, params.getString("replay"));
            commPlayers(player, PORTRAIT, "", -1.0f, player, prose.getPackage(new string_id("eow", "vaderarrived")));
        }
    }
}
