"""Writes BOSS_DESIGN.md from BossTuning.java and the ability descriptions below.

Numbers are read from the Java file, so run this again after changing them:  python scripts/build_boss_design.py
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TUNING = (ROOT / "src/main/java/com/abdur/necromancy/boss/BossTuning.java").read_text(encoding="utf-8")


BODY = json.loads((ROOT / "src/main/resources/assets/necromancy/boss_body/void_leviathan.json").read_text(encoding="utf-8"))


def number(text):
    """A Java number or a product of numbers such as 45 * 20."""
    value = 1.0
    for factor in text.split("*"):
        value *= float(factor.strip().rstrip("fFL"))
    return value


def constant(name):
    found = re.search(r"\b" + name + r"\s*=\s*([^,;{]+)", TUNING)
    if not found:
        raise SystemExit("No constant " + name)
    return number(found.group(1))


def show(value):
    return f"{value:g}"


def seconds(ticks):
    return show(round(ticks / 20, 2))


def percent(fraction):
    return show(round(fraction * 100, 2)) + " %"


MOVES = {}
for m in re.finditer(r'^\s+(normal|special|ultimate)\("(\w+)",\s*([^)]*)\);', TUNING, re.M):
    values = [float(v) for v in m.group(3).split(",")]
    keys = ["phase", "cooldown", "windup", "min", "max", "damage", "size", "duration", "count"]
    MOVES[m.group(2)] = dict(zip(keys, values), tier=m.group(1))

STATS = {}
for m in re.finditer(r'new Stats\("(\w+)",\s*([^)]*)\)', TUNING):
    effective, taken, speed, preferred = [number(v) for v in m.group(2).split(",")]
    STATS[m.group(1)] = dict(effective=effective, taken=taken, speed=speed, preferred=preferred)

PAUSE = [int(v) for v in re.search(r"PAUSE = \{([^}]*)\}", TUNING).group(1).split(",")]

# id: (name, what it does, how to avoid it). {size}, {count}, {damage} are the numbers of the ability,
# {dur} is its duration in seconds.
GUARDIAN = {
    "ancient_slam": ("Ancient Slam", "Two-fist slam on a circle of radius {size} in front; knocks back.", "Leave the circle. A shield does not help."),
    "earthquake_fist": ("Earthquake Fist", "A shock ring runs from the fist out to {size} blocks and throws players up.", "Jump as the ring reaches you."),
    "stone_hammer": ("Stone Hammer", "Heavy blow on a lane {size} long and 3.6 wide; strong knockback.", "Step sideways or block with a shield."),
    "root_snare": ("Root Snare", "Roots burst under up to {count} players and hold them for {dur} s (no walking or jumping).", "Walk off your circle before it closes. After being held you are immune for a while."),
    "thorn_barrage": ("Thorn Barrage", "{count} fans of 7 thorns, 0.7 s apart, that poison for {dur} s.", "Gaps between thorns, a shield, or cover."),
    "natures_wrath": ("Nature's Wrath", "{count} root eruptions, one every 0.5 s, each where the target stands at that moment.", "Keep moving; do not turn back over your own path."),
    "crystal_shatter": ("Crystal Shatter", "{count} volleys of 8 crystal spokes, {size} long, the second turned half a step.", "Stand between spokes, then shift into what was a spoke."),
    "vine_whip": ("Vine Whip", "A lash over a wide cone ({size} blocks) that drags players to him and slows them.", "Get beyond the reach or behind him, or block."),
    "boulder_rain": ("Boulder Rain", "{count} boulders fall on marked circles of radius {size}, the first ones under the players.", "Leave the marked circles."),
    "guardian_roar": ("Guardian Roar", "Blast within {size} blocks: heavy knockback, Slowness and Weakness for {dur} s.", "Get out of the circle or behind a wall."),
    "forest_regeneration": ("Forest Regeneration", "Heals {count} % of max health each second for {dur} s. Only used when hurt.", "Deal {size} damage (as shown on the bar) while he channels: he is staggered."),
    "ancient_barrier": ("Ancient Barrier", "Takes only 10 % damage and reflects projectiles for {dur} s, then releases a pulse of radius {size}.", "Stop shooting; step out of the circle before the pulse."),
    "earth_prison": ("Earth Prison", "A stone wall 3 high closes around the target (radius {size}); after {dur} s the inside erupts.", "Leave before the wall appears, or break through the stone."),
    "spirit_summoning": ("Spirit Summoning", "Calls {count} stone and spirit warriors, at most {size} alive.", "Kill them; they end with him."),
    "natures_blessing": ("Nature's Blessing", "{count} flower circles for {dur} s: they give Regeneration to a player inside and heal the Guardian while empty.", "Stand in the blooms: you heal and he does not."),
    "worldroot_cataclysm": ("Worldroot Cataclysm", "{count} rings out to {size} blocks erupt from the inside outward, 1.5 s apart, and root.", "Step into a ring that has already erupted, or stay outside the next one."),
    "titans_awakening": ("Titan's Awakening", "For {dur} s he is faster and takes 30 % less damage, and makes {count} leaping slams (radius {size}) onto the target.", "Leave each circle as soon as it appears."),
    "wrath_of_the_forgotten_kingdom": ("Wrath of the Forgotten Kingdom", "Calls warriors, then a ghost army charges in lanes {count} times, each time from another side.", "Stand in a gap between the lanes."),
}
FROST = {
    "frost_spike": ("Frost Spike", "Ice spikes race along a line {size} long, leaving short pillars for {dur} s.", "Step off the line."),
    "ice_lance": ("Ice Lance", "A fast lance that follows your position until half a second before it is thrown.", "Move sideways after the chime, block, or use cover."),
    "blizzard_beam": ("Blizzard Beam", "A beam sweeps a 90 degree cone, {size} long, for {dur} s and slows.", "Hide behind a block, or get outside the cone."),
    "frozen_ring": ("Frozen Ring", "A ring of ice (radius {size}) with one opening closes around the target; after {dur} s the inside freezes.", "Leave through the lit opening, or break the ice."),
    "crystal_barrage": ("Crystal Barrage", "{count} homing crystals, shared between up to 3 players.", "Sharp turns, cover or a shield."),
    "snowstorm": ("Snowstorm", "For {dur} s everyone under open sky takes damage and Darkness, except within {size} blocks of her.", "Stay close to her, or get under a roof."),
    "ice_shards": ("Ice Shards", "A short-range fan of {count} shards.", "Keep more than 11 blocks away, or block."),
    "frost_nova": ("Frost Nova", "A burst of radius {size} that freezes for {dur} s and pushes away.", "Back off, or put a wall between you."),
    "frozen_chains": ("Frozen Chains", "Chains up to {count} players, then freezes them for {dur} s.", "Break line of sight or get more than {size} blocks away."),
    "arctic_explosion": ("Arctic Explosion", "{count} ice blasts of radius {size}, 0.6 s apart, at and around the target.", "Leave the circles in the order they appear."),
    "absolute_zero": ("Absolute Zero", "After a long build-up, everyone within {size} blocks who stands still is frozen for {dur} s.", "Keep moving during the last second, or leave the circle."),
    "ice_mirror": ("Ice Mirror", "Places {count} mirrors that shoot shards and send arrows back; she reflects projectiles for {dur} s.", "Break the mirrors in melee."),
    "frozen_domain": ("Frozen Domain", "For {dur} s the whole area freezes except {count} circles that move every cycle.", "Run to a lit circle before each freeze."),
    "crystal_wings": ("Crystal Wings", "She rises 6 blocks for {dur} s and drops {count} crystals on players (radius {size}).", "Shoot her in the air; keep out of the circles."),
    "eternal_frost_aura": ("Eternal Frost Aura", "A freezing aura of radius {size} follows her for {dur} s.", "Fight from range, or hit and step back out."),
    "eternal_winter": ("Eternal Winter", "{count} arms of blizzard rotate around her for {dur} s.", "Walk along with the gap between two arms."),
    "glacial_apocalypse": ("Glacial Apocalypse", "{count} giant icicles, each where the target stands, radius {size}; they leave ice pillars.", "Run out of the circle as soon as it appears."),
    "heart_of_the_frozen_world": ("Heart of the Frozen World", "Everyone she can see within 28 blocks is hit and frozen, except inside {count} marked shelters behind ice walls.", "Get into a shelter or behind solid cover."),
}
DEMON = {
    "crimson_slash": ("Crimson Slash", "A quick cut over a 100 degree arc, {size} blocks.", "Step back or behind him, or block."),
    "hellfire_blade": ("Hellfire Blade", "A burning cut along {size} blocks that leaves fire for {dur} s.", "Sidestep; do not stand in the flames. Fire Resistance stops the ground fire."),
    "demon_dash": ("Demon Dash", "He crosses a lane up to {size} blocks long and cuts everyone in it.", "Step out of the lane, or block."),
    "shadow_cleave": ("Shadow Cleave", "Cuts the front half ({size} blocks), then the back half 0.8 s later.", "Move from the back into the front after the first cut, or get out of reach."),
    "infernal_cross": ("Infernal Cross", "{count} fiery crosses through the target, {size} long, the second turned by 45 degrees.", "Step between the arms, then move again."),
    "blood_moon_strike": ("Blood Moon Strike", "A strike from above where you will be if you keep running the same way (radius {size}); heals him on a hit.", "Stop or change direction after the warning starts."),
    "soul_reaper": ("Soul Reaper", "A ring cut from 4 to {size} blocks; heals him on each hit.", "Run in to his feet, or far out."),
    "flame_tornado": ("Flame Tornado", "{count} fire whirls that follow the target for {dur} s and toss players up.", "Keep walking; they are slower than you."),
    "demonic_roar": ("Demonic Roar", "Blast within {size} blocks: knockback, Weakness and Slowness for {dur} s.", "Get out of the circle or behind a wall."),
    "abyssal_explosion": ("Abyssal Explosion", "A long charge, then an explosion of radius {size} around him.", "Run away as soon as the fire gathers. A shield does not help."),
    "hellfire_domain": ("Hellfire Domain", "{count} burning circles of radius {size} stay for {dur} s.", "Stay out of the fire; Fire Resistance helps."),
    "shadow_clone": ("Shadow Clone", "Calls {count} smaller shadow copies, at most {size} alive.", "Kill them before he absorbs them."),
    "soul_absorption": ("Soul Absorption", "Drains up to 3 players within {size} blocks for {dur} s, ignoring armor, and consumes his clones, healing him.", "Break line of sight or get out of range; kill clones early."),
    "demonic_regeneration": ("Demonic Regeneration", "Heals {count} % of max health each second for {dur} s. Below one third health only.", "Deal {size} damage (as shown on the bar) while he channels: he is staggered."),
    "infernal_meteor": ("Infernal Meteor", "A meteor (radius {size}) on up to 4 players, leaving a burning crater for {dur} s.", "Run out of the circle, then stay out of the crater."),
    "thousand_demon_blades": ("Thousand Demon Blades", "{count} volleys of blades on a checkerboard of 5-block squares that flips each time.", "Move one square over after every volley."),
    "apocalypse_execution": ("Apocalypse Execution", "A mark follows the target and locks 1 s before he lands on it (radius {size}). If it hits nobody he is staggered.", "Wait for the lock, then get out: it punishes him."),
    "eternal_hellstorm": ("Eternal Hellstorm", "For {dur} s everything burns except a calm eye (radius {size}) that circles him.", "Walk with the eye. Fire Resistance also works."),
}
LEVIATHAN = {
    "void_bite": ("Void Bite", "The jaws snap onto a circle of radius {size} in front.", "Step out of the circle or block."),
    "abyssal_tail_sweep": ("Abyssal Tail Sweep", "Sweeps low over 250 degrees, {size} blocks.", "Jump, or get behind it."),
    "dark_pulse": ("Dark Pulse", "{count} rings of 12 slow void orbs.", "Weave between the orbs or use cover."),
    "void_beam": ("Void Beam", "A beam from the mouth sweeps an 80 degree cone, {size} long, for {dur} s.", "Hide behind a block, or get outside the cone."),
    "gravity_crush": ("Gravity Crush", "A field of radius {size} for {dur} s that damages, slows and stops jumping.", "Get out before it lands."),
    "shadow_tentacles": ("Shadow Tentacles", "{count} tentacles rise around the target (at most {size}), each lashing marked spots.", "Step off the marks; cut the tentacles down."),
    "rift_strike": ("Rift Strike", "{count} rifts around the target each cut a line through it, one after another.", "Keep shifting off the line being drawn."),
    "cosmic_roar": ("Cosmic Roar", "Within {size} blocks: a huge knockback and Nausea for {dur} s.", "Get out of the circle or behind a wall."),
    "void_spikes": ("Void Spikes", "3 lines of {count} spikes race outward and launch players.", "Stand between the lines."),
    "dimensional_tear": ("Dimensional Tear", "A wall of torn space across the target for {dur} s.", "Do not cross it; move away from the line."),
    "black_hole": ("Black Hole", "A vortex at the target pulls players for {dur} s and damages its centre (radius {size}).", "Sprint away from it; walking is not enough."),
    "gravity_reversal": ("Gravity Reversal", "Everyone not on one of {count} anchors (radius {size}) is hit and floats up, then falls slowly.", "Stand on a lit anchor."),
    "void_teleportation": ("Void Teleportation", "Reappears behind the target, hitting a circle of radius {size}.", "Leave the marked arrival circle."),
    "reality_distortion": ("Reality Distortion", "Opposite quarters of the area break {count} times in turn, 1.5 s apart; causes Nausea.", "Move into the quarter that is not marked."),
    "abyssal_regeneration": ("Abyssal Regeneration", "Heals {count} % of max health each second for {dur} s with the heart open. Below one third health only.", "Deal {size} damage (as shown on the bar) while it channels; hit the heart."),
    "event_horizon": ("Event Horizon", "Pulls players for {dur} s, then everything within {size} blocks explodes except {count} anchors. The heart opens after.", "Hold on an anchor, then strike the open heart."),
    "world_devourer": ("World Devourer", "The floor turns deadly for {dur} s; {count} platforms appear. The heart opens after.", "Get up on a platform."),
    "eternal_oblivion": ("Eternal Oblivion", "{count} halves of the area are erased one after another, 1.8 s apart.", "Cross into the half that is still whole before each blow."),
}

BOSSES = [
    ("ancient_guardian", "Ancient Guardian", GUARDIAN, "Heart of Nature", "About 12.5 blocks tall.",
     "Head x1.25, arms x1, fists x0.75, body x1. A slow, heavy fighter.",
     "Roots spread over the ground at each new phase."),
    ("frost_queen", "Frost Queen", FROST, "Eternal Frost Crown", "About 5 blocks tall.",
     "One hitbox. A mobile caster that keeps her distance; her wings show from phase 2.",
     "Phase 3 covers the ground around her in frost."),
    ("demon_general", "Demon General", DEMON, "Infernal Katana", "About 14 blocks tall.",
     "Head x1.25, shoulders x1, hands x0.75, body x1. A fast melee commander.",
     "Each new phase draws a ring of hellfire around the battlefield."),
    ("void_leviathan", "Void Leviathan", LEVIATHAN, "Void Core", "A coiled serpent, {tall} blocks tall, {wide} wide and {long} long in "
     "the model in use.",
     "{parts} hitboxes measured from the model. Head x{head}, heart x{heart} (x{core} while open), tail and tentacles x{limb}. The heart opens for {phase_open} s on "
     "a new phase, {ultimate_open} s after Event Horizon and World Devourer, and while it regenerates.",
     "In phase 3 six floating platforms of rift stone rise around the arena, renewed every minute. Its numbers below are written for a body "
     "radius of {radius_ref} blocks; a larger model adds the difference to the picking ranges, to areas centred on the serpent and to the "
     "arena (with the model in use: +{extra} blocks)."),
]


def table(abilities):
    rows = ["| Ability | Kind, phase | What it does | Damage | Range | Cooldown | Warning | How to avoid |",
            "|---|---|---|---|---|---|---|---|"]
    order = {"normal": 0, "special": 1, "ultimate": 2}
    for ability, (name, does, avoid) in sorted(abilities.items(), key=lambda a: order[MOVES[a[0]]["tier"]]):
        m = MOVES[ability]
        values = dict(size=show(m["size"]), count=show(m["count"]), damage=show(m["damage"]), dur=seconds(m["duration"]))
        rows.append("| {} | {}, {}+ | {} | {} | {}-{} | {} s | {} s | {} |".format(
            name, m["tier"], int(m["phase"]), does.format(**values), show(m["damage"]) if m["damage"] else "-",
            show(m["min"]), show(m["max"]), show(m["cooldown"]), seconds(m["windup"]), avoid.format(**values)))
    return "\n".join(rows)


def main():
    described = [a for boss in BOSSES for a in boss[2]]
    if sorted(described) != sorted(MOVES):
        raise SystemExit("Descriptions and numbers differ: " + str(sorted(set(described) ^ set(MOVES))))
    for boss in BOSSES:
        tiers = [MOVES[a]["tier"] for a in boss[2]]
        assert (tiers.count("normal"), tiers.count("special"), tiers.count("ultimate")) == (10, 5, 3), boss[0]

    out = ["# Boss design", "",
           "Generated by `scripts/build_boss_design.py`; do not edit by hand. The numbers come from "
           "`src/main/java/com/abdur/necromancy/boss/BossTuning.java`.", "",
           "Damage is in half hearts before armor. Range and sizes are in blocks. \"Warning\" is the time the ground "
           "marker shows before the first hit.", "",
           "## Rules shared by all bosses", "",
           f"- **Phases:** phase 2 at {percent(constant('PHASE_2_AT'))} health, phase 3 at {percent(constant('PHASE_3_AT'))}. "
           f"The change takes {seconds(constant('TRANSFORM_TICKS'))} s, pushes nearby players back and cannot be damaged. "
           "One hit cannot skip a phase.",
           "- **Choosing an ability:** only those unlocked by the phase, off cooldown, in range and fitting the line of sight "
           "(no beams or weapon blows at a hidden target). Abilities new in the current phase are twice as likely; the last two "
           "used are much less likely.",
           f"- **Pacing:** {', '.join(seconds(p) for p in PAUSE)} s pause after an ability in phases 1, 2, 3. At least "
           f"{seconds(constant('ULTIMATE_LOCKOUT'))} s between ultimates and {seconds(constant('SPECIAL_LOCKOUT'))} s between special powers.",
           f"- **Enrage:** below {percent(constant('ENRAGE_AT'))} health cooldowns and pauses are x{show(constant('ENRAGE_COOLDOWN'))} "
           f"and walking x{show(constant('ENRAGE_SPEED'))}. Warnings stay as long.",
           f"- **Damage taken:** one hit takes at most {percent(constant('MAX_HIT_FRACTION'))} of max health. A staggered boss stops for "
           f"{seconds(constant('STAGGER_TICKS'))} s and takes x{show(constant('STAGGER_DAMAGE'))}. Bosses ignore falling, drowning, "
           "suffocation, slowness, levitation and holding effects.",
           f"- **Holding players:** after being rooted or frozen a player cannot be held again for {seconds(constant('SNARE_IMMUNITY'))} s more.",
           f"- **Targets:** survival players within {show(constant('FOLLOW_RANGE'))} blocks, weighted by damage dealt and distance. Attacks also "
           "hurt pets and mobs that attack the boss.",
           f"- **Anti-cheese:** a target that stays out of sight or more than {show(constant('REPOSITION_RANGE'))} blocks away for "
           f"{seconds(constant('REPOSITION_AFTER'))} s makes the boss move next to it.",
           f"- **Leaving:** with no target for {seconds(constant('CALM_AFTER'))} s the boss heals {percent(constant('CALM_HEAL'))} per second, "
           "never back into an earlier phase. Bosses do not despawn with distance (peaceful difficulty removes them).",
           f"- **Defeat:** a death sequence of a few seconds, then the signature drop (does not despawn) and {show(constant('EXPERIENCE'))} "
           "experience. Off when the `doMobLoot` rule is off.",
           "- **Arena changes:** only ever placed into air, never on a creature, each removes itself by a scheduled block tick (saved with the "
           "world), all removed when the boss dies or is removed, none placed when `mobGriefing` is off.",
           "",
           "### Looks", "",
           "Each phase can have its own model, `<id>_basic`, `<id>_medium` and `<id>_hard` (geometry, texture, glow mask, animations named "
           "`animation.<tier id>.<name>`). A phase without one shows the model `<id>` with its texture variant. Run "
           "`scripts/import_boss_models.py` after models change.", "",
           "### Damage types", "",
           "| Type | Used for | Shield | Armor |", "|---|---|---|---|",
           "| Strike | blades, fists, roars, thrown thorns and shards | blocks | reduces |",
           "| Frost | ice attacks | blocks | reduces |",
           "| Eruption | things from the ground or the sky | no | reduces |",
           "| Burn | burning ground and fire storms (Fire Resistance works) | no | reduces |",
           "| Void | void attacks | no | reduces |",
           "| Soul | life drain | no | ignored |", ""]

    for stats_id, name, abilities, drop, size, notes, arena in BOSSES:
        s = STATS[stats_id]
        radius = (BODY["width"] + BODY["length"]) / 4
        fill = dict(core=show(constant("OPEN_CORE")), phase_open=seconds(constant("CORE_OPEN_ON_PHASE")),
                    ultimate_open=seconds(constant("CORE_OPEN_AFTER_ULTIMATE")), tall=show(round(BODY["height"], 1)),
                    wide=show(round(BODY["width"], 1)), long=show(round(BODY["length"], 1)), parts=len(BODY["parts"]),
                    head=show(constant("LEVIATHAN_HEAD_DAMAGE")), heart=show(constant("LEVIATHAN_CORE_DAMAGE")),
                    limb=show(constant("LEVIATHAN_LIMB_DAMAGE")), radius_ref=show(constant("LEVIATHAN_BODY_RADIUS")),
                    extra=show(round(max(0, radius - constant("LEVIATHAN_BODY_RADIUS")) * constant("LEVIATHAN_GROWTH"), 1)))
        size, notes, arena = size.format(**fill), notes.format(**fill), arena.format(**fill)
        out += [f"## {name}", "",
                f"`/summon necromancy:{stats_id}` or its spawn egg. {size} Drop: **{drop}**.", "",
                f"- Health on the boss bar: {show(s['effective'])} (the game attribute is {show(s['effective'] * s['taken'])}; "
                f"incoming damage is x{show(s['taken'])}).",
                f"- Walking speed attribute {show(s['speed'])}; stops walking at {show(s['preferred'])} blocks.",
                f"- {notes}",
                f"- {arena}", "",
                table(abilities), ""]

    def minion(prefix, name, life, behaviour):
        return "| {} | {} | {} | {} s | {} |".format(name, show(constant(prefix + "_HEALTH")), show(constant(prefix + "_DAMAGE")), life, behaviour)

    out += ["## Summons", "",
            "Summons are not saved with the world, drop no items, and vanish when their boss dies, unloads or is removed.", "",
            "| Summon | Health | Damage | Lasts | Behaviour |", "|---|---|---|---|---|",
            minion("STONE_WARRIOR", "Stone warrior", f"{seconds(constant('MINION_LIFETIME'))} (30 from the ultimate)", "melee"),
            minion("SPIRIT_WARRIOR", "Spirit warrior", seconds(constant("MINION_LIFETIME")), "melee"),
            minion("SHADOW_CLONE", "Shadow clone", "30", "melee; can be consumed by Soul Absorption"),
            minion("ICE_MIRROR", "Ice mirror", "20", "stands still, aims for 1 s then shoots; returns arrows"),
            minion("TENTACLE", "Void tentacle", "15", "stands still, marks a spot for 1 s then lashes it"),
            "",
            "## Items", "",
            "- **Infernal Katana:** 12 attack damage, 1.9 attacks per second, sets the victim on fire for 4 s, 2600 durability, repaired with netherite ingots.",
            "- **Heart of Nature, Eternal Frost Crown, Void Core:** trophies without a power yet. Item textures are placeholders.",
            "",
            "## Not decided yet", "",
            "- Where bosses come from: no natural spawning, biome, structure or summoning ritual is built. An entity type spawned by any "
            "of these is enough to start a fight.",
            "- What the three trophies and the crown do, and whether any drop should be craftable into gear.",
            "- Scaling with the number of players: health and damage are the same for one player or ten.",
            "- Guardian, Demon General and Frost Queen hitboxes are numbers in their classes; only the Leviathan's are measured from its "
            "model, once for all three phases (from the medium model if there is one). A phase model of a very different shape will not "
            "match its hitboxes.",
            "- On a very tall Leviathan the open heart may be out of melee reach, leaving it to arrows.",
            "- A player who pillars far above the ground is safe from most ground attacks while still in sight; the bosses have no answer "
            "to this beyond their projectiles.",
            "- All numbers are a first pass and need play testing.", ""]
    (ROOT / "BOSS_DESIGN.md").write_text("\n".join(out), encoding="utf-8", newline="\n")
    print("wrote", ROOT / "BOSS_DESIGN.md", len(MOVES), "abilities")


if __name__ == "__main__":
    main()
