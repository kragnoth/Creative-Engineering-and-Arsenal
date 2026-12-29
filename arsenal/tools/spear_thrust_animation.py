#!/usr/bin/env python3
"""Writes the planted spear thrust for Better Combat (Player Animator format 3, degrees). Drawn from scratch.

Better Combat plays 20 ticks over one attack and hits in the middle, so the arm is straight at tick 10.
Shape, after how spear fencers thrust: feet set and back hand at the hip, a drive off the back leg with the whole body behind
it, a moment at full length, then back to guard.
"""
import json, pathlib

OUT = pathlib.Path(__file__).parent.parent / "src/main/resources/assets/creative_arsenal/player_animations/spear_planted_thrust.json"

# body: turn (right shoulder back is negative), lean, forward and down in blocks; arms and legs in degrees and model pixels.
# A part's yaw counts the other way round from the body's, so the body's turn as yaw keeps a part facing ahead.
def pose(turn, lean, ahead, down, right, left, legs, item):
    return {
        "body": dict(yaw=turn, pitch=lean, z=-ahead, y=-down),
        "head": dict(yaw=turn, pitch=lean),
        "rightArm": dict(zip(("pitch", "yaw", "roll", "x", "y", "z"), right)),
        "leftArm": dict(zip(("pitch", "yaw", "roll", "x", "y", "z"), left)),
        "rightLeg": dict(zip(("pitch", "yaw", "roll", "y", "z"), legs[0])),
        "leftLeg": dict(zip(("pitch", "yaw", "roll", "y", "z"), legs[1])),
        "rightItem": dict(zip(("pitch", "yaw", "roll", "x", "y", "z"), item)),
    }

DRAWN = pose(-50, 6, -0.12, 0.06, (35, -50, 0, -5, 2, 1), (-62, -5, 0, 5, 2, 0),
             ((22, -25, 0, 12, 2), (-24, -30, 0, 12, -2)), (35, 0, 0, 0, 0, 0))
LONG = pose(38, -14, 0.5, 0.27, (-84, 36, 0, -5, 2, -2), (-74, 40, 0, 5, 2, 0),
            ((-48, 30, 0, 11, -3), (44, 30, 0, 11, 3)), (-84, 0, 0, 0, 0, 5))
HELD = pose(35, -12, 0.46, 0.24, (-80, 33, 0, -5, 2, -2), (-71, 38, 0, 5, 2, 0),
            ((-45, 28, 0, 11, -3), (41, 28, 0, 11, 3)), (-80, 0, 0, 0, 0, 5))
GUARD = pose(0, 0, 0, 0, (19, 3, -6, -5, 2, 0), (-34, 47, 14, 4, 2, -2.6),
             ((0, 0, 0, 12, 0), (0, 0, 0, 12, 0)), (35, -12, 25, 0, 1, 1))

# (tick, pose, how it moves on from here)
KEYS = [(5, DRAWN, "EASEINQUAD"), (7, DRAWN, "EASEINQUAD"), (10, LONG, "EASEOUTQUAD"), (14, HELD, "EASEINOUTSINE"), (20, GUARD, "EASEINOUTSINE")]

moves = [{"tick": t, "easing": ease, "turn": 0, bone: {axis: value}} for t, p, ease in KEYS for bone, axes in p.items() for axis, value in axes.items()]
OUT.parent.mkdir(parents=True, exist_ok=True)
OUT.write_text(json.dumps({"version": 3, "name": "spear_planted_thrust", "author": "Kragnoth", "description": "A two handed thrust from a standing stance",
                           "emote": {"isLoop": False, "returnTick": 0, "beginTick": 5, "endTick": 20, "stopTick": 26, "degrees": True, "moves": moves}}, separators=(",", ":")) + "\n")
