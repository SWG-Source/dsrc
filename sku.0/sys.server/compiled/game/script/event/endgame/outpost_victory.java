package script.event.endgame;

import script.dictionary;
import script.library.ai_lib;
import script.library.create;
import script.library.firework;
import script.library.holiday;
import script.library.utils;
import script.location;
import script.obj_id;
import script.string_id;

public class outpost_victory extends script.base_script
{
    private static final String SCENE = "endgame.outpostVictory";
    private static final String STANDING_FLYOVER = "standingFlyover";
    private static final int SQUAD = 8;
    private static final int TROOPS = 2 * SQUAD;
    private static final String[] REBELS = {
        "dressed_rebel_trooper_human_male_01", "dressed_rebel_trooper_twk_female_01",
        "dressed_rebel_trooper_sullustan_male_01", "dressed_rebel_trooper_human_female_01",
        "dressed_rebel_trooper_bith_m_01", "dressed_rebel_trooper_twk_male_01"
    };

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (!utils.hasScriptVar(self, SCENE) && !hasMessageTo(self, "startParade"))
        {
            messageTo(self, "startParade", null, 1, false);
        }
        return SCRIPT_CONTINUE;
    }

    // The marker loads at freeze. Wait for the restart and the recorded galaxy result.
    public int startParade(obj_id self, dictionary params) throws InterruptedException
    {
        if (utils.hasScriptVar(self, SCENE) || !holiday.isEndgameActive())
        {
            return SCRIPT_CONTINUE;
        }
        String result = holiday.getEndgameResult();
        if (!holiday.isEndgameRestartStage() || result == null)
        {
            messageTo(self, "startParade", null, 5, false);
            return SCRIPT_CONTINUE;
        }
        boolean imperial = "imperial".equals(result) || "neutral".equals(result);
        if (!imperial && !"rebel".equals(result))
        {
            return SCRIPT_CONTINUE;
        }

        // Use the Eisley parade uniforms and weapons without spawning combat or quest NPCs.
        boolean standing = hasObjVar(self, STANDING_FLYOVER);
        obj_id[] scene = new obj_id[TROOPS + 2];
        for (int i = 0; i < TROOPS; ++i)
        {
            String model = imperial ? "dressed_stormtrooper_m" : REBELS[i % REBELS.length];
            obj_id soldier = create.object("object/mobile/" + model + ".iff", station(self, i, i >= SQUAD, standing));
            scene[i] = soldier;
            if (isIdValid(soldier))
            {
                setName(soldier, "");
                setName(soldier, new string_id("mob/creature_names", imperial ? "eow_stormtrooper" : "rebel_troop_city_eow_01"));
                setInvulnerable(soldier, true);
                ai_lib.setDefaultCalmBehavior(soldier, ai_lib.BEHAVIOR_SENTINEL);
                setYaw(soldier, getYaw(self) + (standing || i < SQUAD ? 0 : 180));
                if (!standing)
                {
                    setBaseWalkSpeed(soldier, 1.8f);
                }
                String weapon = imperial ? "carbine_e11" : "carbine_dh17";
                createObject("object/weapon/ranged/carbine/" + weapon + ".iff", soldier, "hold_r");
            }
        }
        // Science Outpost has two visible ground rockets. Neither requires a player launcher.
        String origin = hasObjVar(self, "groundRockets") ? firework.TEMPLATE_SHOW_LAUNCHER :
                (imperial ? "object/static/firework/fx_19.iff" : "object/static/firework/fx_20.iff");
        scene[TROOPS] = create.object(origin, standing ? ground(self, -4.5f, -4) : ground(self, -7, -2.65f));
        scene[TROOPS + 1] = create.object(origin, standing ? ground(self, 4.5f, -4) : ground(self, -7, 2.65f));
        utils.setScriptVar(self, SCENE, scene);
        for (obj_id member : scene)
        {
            if (!isIdValid(member))
            {
                clearScene(self);
                messageTo(self, "startParade", null, 10, false);
                return SCRIPT_CONTINUE;
            }
        }
        // Stagger the two files as at Eisley. One can halt while the other passes.
        nextTurn(self, scene[0], 0, true, result, 2);
        if (!standing)
        {
            nextTurn(self, scene[0], SQUAD, false, result, 8);
        }
        return SCRIPT_CONTINUE;
    }

    // The buildout marker is the centre of the yard, with its yaw along the route.
    private location ground(obj_id self, float across, float along) throws InterruptedException
    {
        location center = getLocation(self);
        double angle = Math.toRadians(getYaw(self));
        float x = center.x + (float)(along * Math.sin(angle) + across * Math.cos(angle));
        float z = center.z + (float)(along * Math.cos(angle) - across * Math.sin(angle));
        return new location(x, getHeightAtLocation(x, z), z, center.area);
    }

    private location station(obj_id self, int index, boolean forward, boolean standing) throws InterruptedException
    {
        int slot = index % SQUAD;
        if (standing)
        {
            // Use the tighter Eisley forecourt spacing to clear the angled starport wall.
            float side = (index < SQUAD ? -8.65f : 8.65f) + (slot % 2 - 0.5f) * 1.30f;
            return ground(self, side, (slot / 2 - 1.5f) * 1.65f);
        }
        float across = (index < SQUAD ? -2.65f : 2.65f) + (slot % 2 - 0.5f) * 1.45f;
        float along = (forward ? 10 : -10) + (slot / 2 - 1.5f) * 2.10f;
        return ground(self, across, along);
    }

    private void nextTurn(obj_id self, obj_id leader, int first, boolean forward, String result, float delay) throws InterruptedException
    {
        dictionary orders = new dictionary();
        orders.put("leader", leader);
        orders.put("first", first);
        orders.put("forward", forward);
        orders.put("result", result);
        messageTo(self, "turn", orders, delay, false);
    }

    public int turn(obj_id self, dictionary orders) throws InterruptedException
    {
        obj_id[] scene = utils.getObjIdArrayScriptVar(self, SCENE);
        if (scene == null || !scene[0].equals(orders.getObjId("leader")))
        {
            return SCRIPT_CONTINUE;
        }
        String result = orders.getString("result");
        if (!holiday.isEndgameRestartStage() || !result.equals(holiday.getEndgameResult()))
        {
            return clearScene(self);
        }
        int first = orders.getInt("first");
        boolean forward = orders.getBoolean("forward");
        boolean standing = hasObjVar(self, STANDING_FLYOVER);
        if (!standing)
        {
            for (int i = first; i < first + SQUAD; ++i)
            {
                obj_id soldier = scene[i];
                if (isIdValid(soldier) && exists(soldier))
                {
                    location target = station(self, i, forward, false);
                    setHomeLocation(soldier, target);
                    setMovementWalk(soldier);
                    pathTo(soldier, target);
                }
            }
        }
        if (first == 0)
        {
            String burst = "rebel".equals(result) ? "appearance/pt_fireworks_empday_reb.prt" : "appearance/pt_fireworks_empday_imp.prt";
            for (int i = TROOPS; i < scene.length; ++i)
            {
                obj_id origin = scene[i];
                if (isIdValid(origin) && exists(origin))
                {
                    stopClientEffectObjByLabel(origin, origin, SCENE, false);
                    if (standing)
                    {
                        String flight = "rebel".equals(result) ? holiday.REBEL_FLYBY_PARTICLE_02 : holiday.IMPERIAL_FLYBY_PARTICLE_02;
                        playClientEffectObj(origin, flight, origin, "", null, SCENE);
                    }
                    playClientEffectObj(origin, burst, origin, "", null, SCENE);
                }
            }
        }
        nextTurn(self, scene[0], first, !forward, result, 15);
        return SCRIPT_CONTINUE;
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        return clearScene(self);
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        return clearScene(self);
    }

    private int clearScene(obj_id self) throws InterruptedException
    {
        obj_id[] scene = utils.getObjIdArrayScriptVar(self, SCENE);
        if (scene != null)
        {
            utils.removeScriptVar(self, SCENE);
            for (int i = 0; i < scene.length; ++i)
            {
                obj_id member = scene[i];
                if (isIdValid(member) && exists(member))
                {
                    if (i >= TROOPS)
                    {
                        stopClientEffectObjByLabel(member, member, SCENE, false);
                    }
                    destroyObject(member);
                }
            }
        }
        return SCRIPT_CONTINUE;
    }
}
