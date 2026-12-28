package script.event.endgame;

import script.dictionary;
import script.library.ai_lib;
import script.library.create;
import script.library.holiday;
import script.library.utils;
import script.location;
import script.obj_id;
import script.string_id;

public class eisley_victory extends script.base_script
{
    private static final String MEMBERS = "endgame.eisleyVictory";
    private static final String DISPLAY = "endgame.eisleyDisplay";
    private static final String FORECOURT = "forecourt";
    private static final int SQUAD = 8;
    private static final String[] REBELS = {
        "dressed_rebel_trooper_human_male_01", "dressed_rebel_trooper_twk_female_01",
        "dressed_rebel_trooper_sullustan_male_01", "dressed_rebel_trooper_human_female_01",
        "dressed_rebel_trooper_bith_m_01", "dressed_rebel_trooper_twk_male_01"
    };

    // Bareheaded uniforms for the Bria group. Only the models are used, without officer roles.
    private static final String[] FORECOURT_REBELS = {
        "dressed_rebel_brigadier_general_moncal_female", "dressed_rebel_brigadier_general_rodian_female_01",
        "dressed_rebel_brigadier_general_human_female_01", "dressed_rebel_brigadier_general_sullustan_male",
        "dressed_rebel_brigadier_general_bith_male", "dressed_rebel_brigadier_general_bith_male"
    };

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (!utils.hasScriptVar(self, MEMBERS) && !hasMessageTo(self, "updateScene"))
        {
            messageTo(self, "updateScene", null, 1, false);
        }
        return SCRIPT_CONTINUE;
    }

    // The holiday loads this marker at score freeze. The parade waits for the restart.
    public int updateScene(obj_id self, dictionary params) throws InterruptedException
    {
        if (utils.hasScriptVar(self, MEMBERS) || !holiday.isEndgameActive())
        {
            return SCRIPT_CONTINUE;
        }
        String result = holiday.getEndgameResult();
        if (!holiday.isEndgameRestartStage() || result == null)
        {
            messageTo(self, "updateScene", null, 5, false);
            return SCRIPT_CONTINUE;
        }

        // A tie uses the Imperial display here only. Never rewrite the galaxy result.
        boolean imperial = "imperial".equals(result) || "neutral".equals(result);
        if (!imperial && !"rebel".equals(result))
        {
            return SCRIPT_CONTINUE;
        }
        boolean forecourt = hasObjVar(self, FORECOURT);
        int marchers = 2 * SQUAD;
        String[] rebels = forecourt ? FORECOURT_REBELS : REBELS;
        obj_id[] members = new obj_id[imperial && !forecourt ? marchers + 5 : marchers];
        for (int i = 0; i < marchers; ++i)
        {
            boolean east = i < SQUAD;
            String model = imperial ? "dressed_stormtrooper_m" : rebels[i % rebels.length];
            String name = imperial ? "eow_stormtrooper" : "rebel_troop_city_eow_01";
            String weapon = imperial ? "carbine/carbine_e11" : "carbine/carbine_dh17";
            members[i] = place(model, name, station(i, !east, forecourt), east ? 90 : -90, weapon);
            if (isIdValid(members[i]))
            {
                // A raw dressed template defaults to 5.5 m/s, faster than a marching file.
                setBaseWalkSpeed(members[i], 1.8f);
            }
        }
        if (imperial && !forecourt)
        {
            // The two officers stand on the south side of the parade route.
            members[marchers] = place("dressed_gcw_imperial_captain", "eow_imperial_captain",
                    ground(3532.9f, -4807.15f), -32, "pistol/pistol_dx2");
            members[marchers + 1] = place("dressed_imperial_officer_m_6", "eow_imperial_leader",
                    ground(3521.05f, -4812.2f), 32, null);
            members[marchers + 2] = place("atst", "eow_gcw_city_at_st_2",
                    ground(3528.9f, -4812.25f), 26, null);
            members[marchers + 3] = place("dressed_scout_trooper_white_white", "eow_scout_trooper",
                    ground(3531.3f, -4807.6f), -20, null);
            obj_id darkTrooper = place("dark_trooper", "eow_dark_trooper",
                    ground(3525.6f, -4808.4f), 15, "carbine/carbine_dxr6");
            if (isIdValid(darkTrooper))
            {
                setScale(darkTrooper, 1.32f);
            }
            members[marchers + 4] = darkTrooper;

        }
        utils.setScriptVar(self, MEMBERS, members);
        for (obj_id member : members)
        {
            if (!isIdValid(member))
            {
                clearScene(self);
                messageTo(self, "updateScene", null, 10, false);
                return SCRIPT_CONTINUE;
            }
        }
        if (!forecourt)
        {
            updateDisplay(self, result);
        }
        // Start the second unit later so one formation can halt while the other marches.
        nextLeg(self, members[0], 0, true, 2);
        nextLeg(self, members[0], SQUAD, false, 8);
        return SCRIPT_CONTINUE;
    }

    private location ground(float x, float z) throws InterruptedException
    {
        return new location(x, getHeightAtLocation(x, z), z, "tatooine");
    }

    private location station(int index, boolean east, boolean forecourt) throws InterruptedException
    {
        if (forecourt)
        {
            // Across the open ground between the Lucky Despot and the south arch.
            int slot = index % SQUAD;
            float x = (east ? 3395.0f : 3380.75f) + (slot / 2) * 1.65f;
            float z = (index < SQUAD ? -4666.9f : -4661.6f) + (slot % 2) * 1.30f;
            return ground(x, z);
        }
        // Two files of four on each side of the open lane to the starport.
        int slot = index % SQUAD;
        float x = (east ? 3527.25f : 3507.25f) + (slot / 2) * 2.10f;
        float z = (index < SQUAD ? -4805.1f : -4799.8f) + (slot % 2) * 1.45f;
        return ground(x, z);
    }

    private obj_id place(String model, String name, location at, float yaw, String weapon) throws InterruptedException
    {
        // Use the dressed appearance without the ordinary mission, combat or vendor scripts.
        obj_id actor = create.object("object/mobile/" + model + ".iff", at);
        if (isIdValid(actor))
        {
            setName(actor, "");
            setName(actor, new string_id("mob/creature_names", name));
            setInvulnerable(actor, true);
            ai_lib.setDefaultCalmBehavior(actor, ai_lib.BEHAVIOR_SENTINEL);
            setYaw(actor, yaw);
            if (weapon != null)
            {
                createObject("object/weapon/ranged/" + weapon + ".iff", actor, "hold_r");
            }
        }
        return actor;
    }

    private void nextLeg(obj_id self, obj_id leader, int first, boolean east, float delay) throws InterruptedException
    {
        dictionary orders = new dictionary();
        orders.put("leader", leader);
        orders.put("first", first);
        orders.put("east", east);
        messageTo(self, "march", orders, delay, false);
    }

    public int march(obj_id self, dictionary orders) throws InterruptedException
    {
        obj_id[] members = utils.getObjIdArrayScriptVar(self, MEMBERS);
        if (members == null || !holiday.isEndgameRestartStage())
        {
            return clearScene(self);
        }
        // A delayed leg from a previous run must not drive a replacement parade.
        if (!members[0].equals(orders.getObjId("leader")))
        {
            return SCRIPT_CONTINUE;
        }
        boolean forecourt = hasObjVar(self, FORECOURT);
        int first = orders.getInt("first");
        boolean east = orders.getBoolean("east");
        for (int i = first; i < first + SQUAD; ++i)
        {
            obj_id soldier = members[i];
            if (isIdValid(soldier) && exists(soldier))
            {
                location target = station(i, east, forecourt);
                setHomeLocation(soldier, target);
                setMovementWalk(soldier);
                pathTo(soldier, target);
            }
        }
        if (!forecourt && first == 0)
        {
            updateDisplay(self, holiday.getEndgameResult());
        }
        // Both routes leave time for a halt before the reversal.
        nextLeg(self, members[0], first, !east, 15);
        return SCRIPT_CONTINUE;
    }

    // Use the visible faction fireworks as stationary origins. The marker is GM-only.
    // On each turn of the first squad, send both flights at once to their observers.
    private void updateDisplay(obj_id self, String result) throws InterruptedException
    {
        boolean imperial = "imperial".equals(result) || "neutral".equals(result);
        if (!imperial && !"rebel".equals(result))
        {
            return;
        }
        String template = imperial ? "object/static/firework/fx_19.iff" : "object/static/firework/fx_20.iff";
        String flight = imperial ? holiday.IMPERIAL_FLYBY_PARTICLE_02 : holiday.REBEL_FLYBY_PARTICLE_02;
        String burst = imperial ? "appearance/pt_fireworks_empday_imp.prt" : "appearance/pt_fireworks_empday_reb.prt";
        obj_id[] display = utils.getObjIdArrayScriptVar(self, DISPLAY);
        if (display == null)
        {
            display = new obj_id[2];
        }
        for (int i = 0; i < display.length; ++i)
        {
            obj_id origin = display[i];
            if (!isIdValid(origin) || !exists(origin))
            {
                // The template plays its own initial burst. Wait for the next turn
                // before addressing effects to its newly created client object.
                display[i] = create.object(template, station(i * SQUAD, i == 1, false));
                continue;
            }
            stopClientEffectObjByLabel(origin, origin, DISPLAY, false);
            playClientEffectObj(origin, flight, origin, "", null, DISPLAY);
            playClientEffectObj(origin, burst, origin, "", null, DISPLAY);
        }
        utils.setScriptVar(self, DISPLAY, display);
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
        obj_id[] display = utils.getObjIdArrayScriptVar(self, DISPLAY);
        if (display != null)
        {
            utils.removeScriptVar(self, DISPLAY);
            for (obj_id origin : display)
            {
                if (isIdValid(origin) && exists(origin))
                {
                    stopClientEffectObjByLabel(origin, origin, DISPLAY, false);
                    destroyObject(origin);
                }
            }
        }
        obj_id[] members = utils.getObjIdArrayScriptVar(self, MEMBERS);
        if (members != null)
        {
            utils.removeScriptVar(self, MEMBERS);
            for (obj_id actor : members)
            {
                if (isIdValid(actor) && exists(actor))
                {
                    destroyObject(actor);
                }
            }
        }
        return SCRIPT_CONTINUE;
    }
}

