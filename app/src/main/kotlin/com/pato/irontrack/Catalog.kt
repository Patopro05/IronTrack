package com.pato.irontrack

// Pato's gym gear + 60 hypertrophy/recomp exercises with fractional muscle activation.
// Weights follow RP / EMG fractional-set conventions (primary=1.0, synergist=0.3-0.65, stabilizer=0.1-0.25).

object Catalog {

    fun defaultEquipment(): MutableList<Equipment> = mutableListOf(
        Equipment("bench_flat", "Flat Bench", "Standard horizontal bench", true),
        Equipment("bench_incline", "Incline Bench", "Adjustable 30-45 deg", true),
        Equipment("bench_decline", "Decline Benches (x3)", "2 crunch/DB decline benches + 1 barbell decline press", true),
        Equipment("dumbbells", "Dumbbells", "Free dumbbell pairs", true),
        Equipment("kettlebells", "Kettlebells", "Single / pair kettlebells", true),
        Equipment("cables", "5-Stack Cable Jungle", "Lat pulldown, seated row, high pulley & dual crossover towers", true),
        Equipment("pec_deck", "Pec Deck", "Chest fly / rear delt machine", true),
        Equipment(
            "leg_press", "Leg Press", "45 deg sled leg press machine", true,
            baseWeightKg = 0.0,
            weightNote = "45 deg sled (~71% effective load) - log plates loaded consistently"
        ),
        Equipment("shoulder_machine", "Shoulder Press Machine", "Guided overhead machine", true),
        Equipment("chair", "Normal Chair", "Seated support / split squats", true),
        Equipment("pullup_bar", "Pull-Up Bar", "Overhead pull-up / multi-grip cable bridge bar", true),
        Equipment("leg_ext", "Leg Extension / Seated Curl", "Dual seated quad extension & seated hamstring curl", true),
        Equipment("leg_curl", "Lying Leg Curl", "Prone hamstring curl machine", true),
        Equipment("hip_abductor_adductor", "Abductor / Adductor Machine", "Seated outer & inner thigh machine", true),
        Equipment("glute_kickback", "Glute Kickback Machine", "Pin-stack standing rear leg kickback", true),
        Equipment(
            "seated_calf", "Seated Calf Raise (Costurera)", "Plate-loaded knee-pad calf machine", true,
            baseWeightKg = 11.3,
            weightNote = "Empty machine base = 11.3 kg (25 lb) - log plates only or total consistently"
        ),
        Equipment("preacher", "Preacher Curl (Predicador)", "Bicep pad curl machine", true),
        Equipment(
            "smith", "Smith Machine", "Guided vertical barbell rail", true,
            baseWeightKg = 0.0,
            weightNote = "Counterbalanced rail varies (7-11 kg) - log plates consistently"
        ),
        Equipment(
            "barbell_free", "Free Squat Barbell", "Barra libre / squat rack", true,
            baseWeightKg = 20.0,
            weightNote = "Standard Olympic barbell = 20 kg (45 lb)"
        ),
        Equipment("bodyweight", "Bodyweight", "No machine needed", true)
    )

    val builtInExercises: List<Exercise> = listOf(
        // ==================== CHEST ====================
        Exercise(
            "db_flat_press", "Dumbbell Flat Press", Muscle.CHEST, "Mid Chest (Sternal)",
            mapOf(Muscle.CHEST to 1.0, Muscle.TRICEPS to 0.35, Muscle.SHOULDERS to 0.25),
            listOf("bench_flat", "dumbbells"), 4, 8, 12, 75,
            "Retract shoulder blades, elbows ~45 deg from torso. Deep controlled stretch at bottom, press cleanly.",
            "Unsteady or bench busy? Swap to Smith Flat Press or Pec Deck."
        ),
        Exercise(
            "db_incline_press", "Incline Dumbbell Press", Muscle.CHEST, "Upper Chest (Clavicular)",
            mapOf(Muscle.CHEST to 1.0, Muscle.SHOULDERS to 0.35, Muscle.TRICEPS to 0.30),
            listOf("bench_incline", "dumbbells"), 3, 8, 12, 75,
            "Bench at 30 deg (not 45 deg so front delts don't steal load). Lower to upper chest, drive smoothly.",
            "Bench taken? Use Smith Incline Press or Low-to-High Cable Fly."
        ),
        Exercise(
            "smith_incline_press", "Smith Incline Press", Muscle.CHEST, "Upper Chest (Guided)",
            mapOf(Muscle.CHEST to 1.0, Muscle.SHOULDERS to 0.30, Muscle.TRICEPS to 0.30),
            listOf("smith", "bench_incline"), 3, 8, 12, 75,
            "Align upper chest directly under rail. 2s eccentric pause near collarbone, strong press.",
            "Rail feels tight? Switch to Incline Dumbbell Press."
        ),
        Exercise(
            "decline_db_press", "Decline Dumbbell Press", Muscle.CHEST, "Lower Chest (Costal)",
            mapOf(Muscle.CHEST to 1.0, Muscle.TRICEPS to 0.35, Muscle.SHOULDERS to 0.15),
            listOf("bench_decline", "dumbbells"), 3, 10, 12, 75,
            "Lock shins securely. Press over lower sternum; minimal shoulder strain.",
            "Head rush on decline? Swap to High-to-Low Cable Fly."
        ),
        Exercise(
            "bb_decline_press", "Barbell Decline Bench Press", Muscle.CHEST, "Lower Chest Heavy Compound",
            mapOf(Muscle.CHEST to 1.0, Muscle.TRICEPS to 0.45, Muscle.SHOULDERS to 0.25),
            listOf("bench_decline", "barbell_free"), 3, 8, 12, 120,
            "Lock legs firmly, grip just outside shoulders. Lower bar smoothly to lower chest and drive straight up.",
            "No spotter? Swap to Decline Dumbbell Press or High-to-Low Cable Fly."
        ),
        Exercise(
            "pec_deck_fly", "Pec Deck Fly", Muscle.CHEST, "Mid Chest Isolation",
            mapOf(Muscle.CHEST to 1.0, Muscle.SHOULDERS to 0.15),
            listOf("pec_deck"), 3, 12, 15, 60,
            "Seat so handles align mid-chest. Think 'bring biceps together', hold 1s peak squeeze.",
            "Machine busy? Do Cable Chest Fly."
        ),
        Exercise(
            "cable_fly", "Cable Chest Fly (Mid)", Muscle.CHEST, "Mid Chest Constant Tension",
            mapOf(Muscle.CHEST to 1.0, Muscle.SHOULDERS to 0.15),
            listOf("cables"), 3, 12, 15, 60,
            "Chest-height pulleys, staggered stance, soft elbows, hug-a-tree arc across sternum.",
            "Cables busy? Use Pec Deck Fly."
        ),
        Exercise(
            "cable_low_high_fly", "Low-to-High Cable Fly", Muscle.CHEST, "Upper Chest Isolation",
            mapOf(Muscle.CHEST to 1.0, Muscle.SHOULDERS to 0.20),
            listOf("cables"), 3, 12, 15, 60,
            "Pulleys at bottom, scoop hands upward to eye-level squeezing upper pecs.",
            "Swap to Incline Dumbbell Press if pulleys taken."
        ),
        Exercise(
            "cable_high_low_fly", "High-to-Low Cable Fly", Muscle.CHEST, "Lower Chest Isolation",
            mapOf(Muscle.CHEST to 1.0, Muscle.SHOULDERS to 0.10),
            listOf("cables"), 3, 12, 15, 60,
            "High pulleys, slight forward lean, sweep down toward belt buckle squeezing lower chest.",
            "Swap to Decline Dumbbell Press or Pec Deck."
        ),
        Exercise(
            "pushups", "Controlled Push-Ups", Muscle.CHEST, "Mid Chest + Core Brace",
            mapOf(Muscle.CHEST to 1.0, Muscle.TRICEPS to 0.35, Muscle.SHOULDERS to 0.25, Muscle.CORE to 0.15),
            listOf("bodyweight"), 3, 12, 20, 60,
            "Rigid plank, chest touches near floor in 2s, full protraction at top.",
            "Too easy? Elevate feet on Normal Chair."
        ),

        // ==================== BACK & LATS ====================
        Exercise(
            "pullups", "Pull-Ups (Pronated)", Muscle.BACK, "Lats (Back Width)",
            mapOf(Muscle.BACK to 1.0, Muscle.BICEPS to 0.40, Muscle.FOREARMS to 0.30, Muscle.TRAPS to 0.20),
            listOf("pullup_bar"), 4, 6, 10, 90,
            "Grip slightly wider than shoulders. Drive elbows down toward ribs, full dead-hang stretch.",
            "Too heavy for 6+ reps? Swap to Cable Lat Pulldown."
        ),
        Exercise(
            "chinups", "Chin-Ups (Underhand)", Muscle.BACK, "Lower Lats + Heavy Biceps",
            mapOf(Muscle.BACK to 1.0, Muscle.BICEPS to 0.60, Muscle.FOREARMS to 0.30),
            listOf("pullup_bar"), 3, 6, 10, 90,
            "Shoulder-width palms facing you. Pull chest to bar keeping torso controlled.",
            "Use Cable Lat Pulldown with close underhand grip."
        ),
        Exercise(
            "cable_lat_pulldown", "Cable Lat Pulldown (Wide)", Muscle.BACK, "Lats (Upper Width)",
            mapOf(Muscle.BACK to 1.0, Muscle.BICEPS to 0.35, Muscle.FOREARMS to 0.20),
            listOf("cables"), 4, 10, 12, 75,
            "Slight 15 deg lean back, pull wide bar to upper chest leading with elbows, control stretch up.",
            "Wide bar busy? Use Close-Grip V-Bar Pulldown or Pull-Ups."
        ),
        Exercise(
            "cable_close_grip_pulldown", "Close-Grip Lat Pulldown (V-Bar)", Muscle.BACK, "Lower Lats + Mid-Back Stretch",
            mapOf(Muscle.BACK to 1.0, Muscle.BICEPS to 0.45, Muscle.FOREARMS to 0.25),
            listOf("cables"), 3, 10, 12, 75,
            "Neutral V-bar or close attachment on lat stack. Drive elbows straight down to ribs with chest tall.",
            "Lat stack busy? Swap to Chin-Ups or Cable Seated Row."
        ),
        Exercise(
            "cable_straight_arm_pulldown", "Straight-Arm Cable Pulldown", Muscle.BACK, "Pure Lat Isolation (High Stack)",
            mapOf(Muscle.BACK to 1.0, Muscle.TRICEPS to 0.20, Muscle.CORE to 0.15),
            listOf("cables"), 3, 12, 16, 60,
            "Standing at high pulley with rope or straight bar. Hinge slightly, sweep straight arms down to hips squeezing lats.",
            "High stack taken? Swap to Wide Lat Pulldown."
        ),
        Exercise(
            "cable_seated_row", "Cable Seated Row", Muscle.BACK, "Mid-Back Thickness (Rhomboids)",
            mapOf(Muscle.BACK to 1.0, Muscle.TRAPS to 0.40, Muscle.BICEPS to 0.30, Muscle.SHOULDERS to 0.20),
            listOf("cables"), 3, 10, 14, 75,
            "Tall chest, pull handle to navel, squeeze shoulder blades 1s without swinging lower back.",
            "Cables busy? Do Chest-Supported Incline DB Row."
        ),
        Exercise(
            "chest_supported_db_row", "Chest-Supported Incline Row", Muscle.BACK, "Upper/Mid Back (Zero Lower-Back Fatigue)",
            mapOf(Muscle.BACK to 1.0, Muscle.TRAPS to 0.45, Muscle.SHOULDERS to 0.25, Muscle.BICEPS to 0.25),
            listOf("bench_incline", "dumbbells"), 3, 10, 12, 75,
            "Lie chest-down on 30-45 deg incline bench. Row dumbbells to hips/ribs with strict pause.",
            "Incline bench busy? Use One-Arm DB Row or Cable Seated Row."
        ),
        Exercise(
            "db_one_arm_row", "One-Arm Dumbbell Row", Muscle.BACK, "Lats + Mid-Back Unilateral",
            mapOf(Muscle.BACK to 1.0, Muscle.BICEPS to 0.30, Muscle.FOREARMS to 0.25, Muscle.TRAPS to 0.25),
            listOf("dumbbells", "bench_flat"), 3, 10, 12, 60,
            "Brace hand on flat bench, flat spine. Sweep dumbbell back toward hip pocket (arc, not straight up).",
            "No bench free? Brace hand on a Normal Chair."
        ),
        Exercise(
            "bb_row", "Free Barbell Row", Muscle.BACK, "Full Back Thickness",
            mapOf(Muscle.BACK to 1.0, Muscle.TRAPS to 0.45, Muscle.BICEPS to 0.30, Muscle.HAMSTRINGS to 0.15),
            listOf("barbell_free"), 3, 8, 12, 90,
            "Hinge 45 deg, brace abs hard, pull bar to lower ribs without body English.",
            "Lower back tired? Swap to Chest-Supported Incline Row or Smith Row."
        ),
        Exercise(
            "smith_row", "Smith Machine Row", Muscle.BACK, "Mid-Back (Guided Path)",
            mapOf(Muscle.BACK to 1.0, Muscle.TRAPS to 0.40, Muscle.BICEPS to 0.30),
            listOf("smith"), 3, 10, 12, 75,
            "Hinge cleanly under Smith bar, strict upper-back squeeze each rep.",
            "Smith taken? Use One-Arm Dumbbell Row."
        ),
        Exercise(
            "kb_row", "Kettlebell Gorilla Row", Muscle.BACK, "Lats + Core Anti-Rotation",
            mapOf(Muscle.BACK to 1.0, Muscle.FOREARMS to 0.25, Muscle.CORE to 0.20, Muscle.BICEPS to 0.25),
            listOf("kettlebells"), 3, 10, 14, 60,
            "Wide stance, hinge deeply, pull kettlebell to hip with zero torso twist.",
            "Lower back fatigued? Switch to Cable Seated Row."
        ),

        // ==================== TRAPS ====================
        Exercise(
            "db_shrugs", "Dumbbell Shrugs", Muscle.TRAPS, "Upper Traps Isolation",
            mapOf(Muscle.TRAPS to 1.0, Muscle.FOREARMS to 0.35),
            listOf("dumbbells"), 3, 12, 16, 60,
            "Stand tall, slight forward lean, shrug straight up toward ears (no rolling), pause 1s at top.",
            "Grip slipping? Use Smith Machine Shrugs."
        ),
        Exercise(
            "smith_shrugs", "Smith Machine Shrugs", Muscle.TRAPS, "Upper Traps Heavy Load",
            mapOf(Muscle.TRAPS to 1.0, Muscle.FOREARMS to 0.35),
            listOf("smith"), 3, 10, 15, 60,
            "Straight vertical pull, keep arms straight, pause cleanly at peak contraction.",
            "Swap to Dumbbell Shrugs."
        ),

        // ==================== SHOULDERS ====================
        Exercise(
            "shoulder_press_machine", "Shoulder Press Machine", Muscle.SHOULDERS, "Front & Side Delts",
            mapOf(Muscle.SHOULDERS to 1.0, Muscle.TRICEPS to 0.35, Muscle.TRAPS to 0.20),
            listOf("shoulder_machine"), 4, 8, 12, 75,
            "Seat so handles begin at ear level. Press smoothly without flaring ribs.",
            "Busy? Use Seated Dumbbell Shoulder Press on Chair."
        ),
        Exercise(
            "chair_db_shoulder_press", "Seated DB Shoulder Press", Muscle.SHOULDERS, "Front & Side Delts",
            mapOf(Muscle.SHOULDERS to 1.0, Muscle.TRICEPS to 0.35, Muscle.TRAPS to 0.20),
            listOf("chair", "dumbbells"), 3, 8, 12, 75,
            "Sit tall, elbows angled 30 deg forward (scapular plane) for joint safety, press overhead.",
            "Want stability? Use Shoulder Press Machine."
        ),
        Exercise(
            "db_arnold_press", "Seated Arnold Press", Muscle.SHOULDERS, "All 3 Delt Heads (High TUT)",
            mapOf(Muscle.SHOULDERS to 1.0, Muscle.TRICEPS to 0.30),
            listOf("chair", "dumbbells"), 3, 10, 12, 75,
            "Start palms facing you at chin, rotate out smoothly while pressing overhead.",
            "Keep weight moderate; swap to standard DB Press if fatigued."
        ),
        Exercise(
            "db_lateral_raise", "Dumbbell Lateral Raise", Muscle.SHOULDERS, "Side Delts (Width Isolation)",
            mapOf(Muscle.SHOULDERS to 1.0, Muscle.TRAPS to 0.15),
            listOf("dumbbells"), 4, 12, 16, 45,
            "Slight lean forward, push dumbbells OUT toward walls (not straight up) to shoulder height.",
            "Use Cable Lateral Raise for stronger bottom stretch."
        ),
        Exercise(
            "cable_lateral_raise", "Cable Lateral Raise", Muscle.SHOULDERS, "Side Delts (Constant Tension)",
            mapOf(Muscle.SHOULDERS to 1.0, Muscle.TRAPS to 0.10),
            listOf("cables"), 3, 12, 16, 45,
            "Wrist-height low pulley across body. Sweep smoothly to shoulder height without shrugging.",
            "Cables busy? Do Dumbbell Lateral Raise."
        ),
        Exercise(
            "pec_deck_rear_delt", "Reverse Pec Deck", Muscle.SHOULDERS, "Rear Delts Isolation",
            mapOf(Muscle.SHOULDERS to 1.0, Muscle.TRAPS to 0.30, Muscle.BACK to 0.25),
            listOf("pec_deck"), 3, 12, 15, 60,
            "Face pad, neutral/palms-down grip, push outward in wide arc keeping traps relaxed.",
            "Taken? Do Cable Face Pull or Seated Rear Delt DB Fly."
        ),
        Exercise(
            "cable_face_pull", "Cable Face Pull", Muscle.SHOULDERS, "Rear Delts + External Rotators",
            mapOf(Muscle.SHOULDERS to 0.90, Muscle.TRAPS to 0.45, Muscle.BACK to 0.30),
            listOf("cables"), 3, 14, 18, 45,
            "Forehead-height rope, pull toward temples while spreading rope ends apart. Posture gold.",
            "Taken? Use Reverse Pec Deck or Cross-Cable Rear Delt Fly."
        ),
        Exercise(
            "cable_crossover_rear_delt", "Cross-Cable Rear Delt Fly", Muscle.SHOULDERS, "Rear Delts (Dual Crossover)",
            mapOf(Muscle.SHOULDERS to 1.0, Muscle.TRAPS to 0.30, Muscle.BACK to 0.20),
            listOf("cables"), 3, 12, 16, 60,
            "Between dual facing stacks at shoulder height, grab opposite cables without handles and sweep arms wide back.",
            "Crossover busy? Swap to Reverse Pec Deck or Cable Face Pull."
        ),
        Exercise(
            "db_rear_delt_fly", "Seated Rear Delt DB Fly", Muscle.SHOULDERS, "Rear Delts (Free Weight)",
            mapOf(Muscle.SHOULDERS to 1.0, Muscle.TRAPS to 0.25),
            listOf("chair", "dumbbells"), 3, 12, 16, 45,
            "Sit on edge of chair, chest near knees, sweep light dumbbells wide toward ceiling.",
            "Use Reverse Pec Deck for easier isolation."
        ),

        // ==================== BICEPS ====================
        Exercise(
            "preacher_curl", "Preacher Curl (Predicador)", Muscle.BICEPS, "Short Head & Peak Stretch",
            mapOf(Muscle.BICEPS to 1.0, Muscle.FOREARMS to 0.15),
            listOf("preacher"), 3, 10, 14, 60,
            "Armpits locked over pad. Slow 3s descent into deep stretch, curl smoothly without shoulder heave.",
            "Predicador busy? Switch to Incline Dumbbell Curl."
        ),
        Exercise(
            "incline_db_curl", "Incline Dumbbell Curl", Muscle.BICEPS, "Long Head Stretch",
            mapOf(Muscle.BICEPS to 1.0, Muscle.FOREARMS to 0.15),
            listOf("bench_incline", "dumbbells"), 3, 10, 14, 60,
            "45 deg incline, elbows stay behind torso entire set. Massive long-head hypertrophy stretch.",
            "Bench busy? Use Standing Cable Curl or Preacher Curl."
        ),
        Exercise(
            "cable_bicep_curl", "Cable Bicep Curl", Muscle.BICEPS, "Full Bicep (Even Tension)",
            mapOf(Muscle.BICEPS to 1.0, Muscle.FOREARMS to 0.20),
            listOf("cables"), 3, 12, 15, 45,
            "Low pulley straight bar or EZ/rope, elbows glued to ribs, squeeze 1s at top.",
            "Swap to Dumbbell Hammer Curl if pulley busy."
        ),
        Exercise(
            "db_hammer_curl", "Dumbbell Hammer Curl", Muscle.BICEPS, "Brachialis + Forearms",
            mapOf(Muscle.BICEPS to 1.0, Muscle.FOREARMS to 0.55),
            listOf("dumbbells"), 3, 10, 14, 45,
            "Thumbs-up neutral grip, strict elbows. Builds arm width and forearm thickness.",
            "Swap to Preacher Curl or Cable Reverse Curl."
        ),

        // ==================== TRICEPS ====================
        Exercise(
            "cable_tricep_pushdown", "Cable Tricep Pushdown", Muscle.TRICEPS, "Lateral & Medial Heads",
            mapOf(Muscle.TRICEPS to 1.0),
            listOf("cables"), 3, 10, 15, 60,
            "High pulley rope/bar, elbows pinned to ribs, lock out fully at bottom without leaning over.",
            "Busy? Do Overhead DB Tricep Extension."
        ),
        Exercise(
            "cable_overhead_tricep", "Cable Overhead Rope Ext", Muscle.TRICEPS, "Long Head Stretch (Best Mass)",
            mapOf(Muscle.TRICEPS to 1.0),
            listOf("cables"), 3, 10, 14, 60,
            "Face away from mid/low pulley, elbows overhead, stretch behind head then extend forward.",
            "Swap to Overhead DB Tricep Ext."
        ),
        Exercise(
            "db_overhead_tricep", "Overhead DB Tricep Ext", Muscle.TRICEPS, "Long Head Stretch",
            mapOf(Muscle.TRICEPS to 1.0),
            listOf("dumbbells"), 3, 10, 14, 60,
            "Seated or standing, elbows narrow beside head, deep stretch behind neck, clean lockout.",
            "Elbows sensitive? Switch to Cable Pushdown."
        ),
        Exercise(
            "db_skullcrusher", "Flat Bench DB Skullcrusher", Muscle.TRICEPS, "Long + Lateral Heads",
            mapOf(Muscle.TRICEPS to 1.0),
            listOf("bench_flat", "dumbbells"), 3, 10, 14, 60,
            "Lie flat, upper arms angled slightly back, bend elbows to lower bells beside ears, extend.",
            "Swap to Cable Overhead Rope Extension."
        ),
        Exercise(
            "chair_dips", "Chair / Bench Tricep Dips", Muscle.TRICEPS, "Triceps + Lower Chest",
            mapOf(Muscle.TRICEPS to 1.0, Muscle.CHEST to 0.30, Muscle.SHOULDERS to 0.20),
            listOf("chair"), 3, 12, 16, 60,
            "Back close to chair edge, lower to 90 deg elbows (don't over-stretch front shoulder), press.",
            "Shoulders tight? Swap to Cable Pushdown."
        ),

        // ==================== FOREARMS ====================
        Exercise(
            "cable_reverse_curl", "Cable Reverse Curl", Muscle.FOREARMS, "Brachioradialis & Extensors",
            mapOf(Muscle.FOREARMS to 1.0, Muscle.BICEPS to 0.40),
            listOf("cables"), 3, 12, 16, 45,
            "Overhand palms-down grip on low cable bar, keep wrists straight, slow controlled reps.",
            "Use Dumbbell Hammer Curl."
        ),
        Exercise(
            "db_wrist_curl", "Seated Bench Wrist Curl", Muscle.FOREARMS, "Forearm Flexors Isolation",
            mapOf(Muscle.FOREARMS to 1.0),
            listOf("bench_flat", "dumbbells"), 3, 15, 20, 45,
            "Forearms resting on flat bench, let dumbbell roll to fingertips, curl wrists fully up.",
            "Swap to Cable Reverse Curl."
        ),

        // ==================== QUADS ====================
        Exercise(
            "bb_free_squat", "Free Barbell Squat", Muscle.QUADS, "Full Quads + Glute Power",
            mapOf(Muscle.QUADS to 1.0, Muscle.GLUTES to 0.55, Muscle.HAMSTRINGS to 0.15, Muscle.CORE to 0.15),
            listOf("barbell_free"), 4, 6, 10, 90,
            "Bar on upper traps, brace 360 deg core, break knees + hips to parallel, drive through mid-foot.",
            "Form or knees feel off? Swap to Smith Squat or Leg Press."
        ),
        Exercise(
            "smith_squat", "Smith Machine Squat", Muscle.QUADS, "Quad-Biased Squat",
            mapOf(Muscle.QUADS to 1.0, Muscle.GLUTES to 0.45),
            listOf("smith"), 4, 8, 12, 90,
            "Feet slightly forward of rail for upright torso and huge quad stretch. Deep controlled reps.",
            "Smith busy? Use Leg Press or Goblet Squat."
        ),
        Exercise(
            "leg_press", "Leg Press", Muscle.QUADS, "Quads (Low-Mid Foot Stance)",
            mapOf(Muscle.QUADS to 1.0, Muscle.GLUTES to 0.45, Muscle.HAMSTRINGS to 0.15),
            listOf("leg_press"), 4, 10, 15, 75,
            "Lower back stays glued to pad (don't curl pelvis up). Full knee bend, press without snapping lock.",
            "Machine busy? Switch to Goblet Squat or Bulgarian Split Squat."
        ),
        Exercise(
            "leg_extension", "Leg Extension", Muscle.QUADS, "Rectus Femoris Isolation",
            mapOf(Muscle.QUADS to 1.0),
            listOf("leg_ext"), 3, 12, 15, 60,
            "Align knee joint with machine pivot, pull handles to lock hips down, 1s pause at top.",
            "Taken? Do Chair Bulgarian Split Squat."
        ),
        Exercise(
            "kb_goblet_squat", "Kettlebell Goblet Squat", Muscle.QUADS, "Quads + Upright Posture",
            mapOf(Muscle.QUADS to 1.0, Muscle.GLUTES to 0.45, Muscle.CORE to 0.20),
            listOf("kettlebells"), 3, 12, 15, 60,
            "Bell tight at collarbone, heels flat, sit deep between knees keeping torso tall.",
            "Need heavier load? Hold a heavy Dumbbell vertically."
        ),
        Exercise(
            "chair_split_squat", "Bulgarian Split Squat", Muscle.QUADS, "Unilateral Quads + Glutes",
            mapOf(Muscle.QUADS to 1.0, Muscle.GLUTES to 0.65, Muscle.HAMSTRINGS to 0.20),
            listOf("chair", "dumbbells"), 3, 10, 12, 75,
            "Back foot on chair/bench, drop back knee straight down, drive hard through front full foot.",
            "Balance tricky? Drop dumbbells to bodyweight or use Leg Press."
        ),
        Exercise(
            "hip_adduction", "Hip Adduction (Aductores)", Muscle.QUADS, "Inner Thighs (Adductors)",
            mapOf(Muscle.QUADS to 1.0, Muscle.GLUTES to 0.15),
            listOf("hip_abductor_adductor"), 3, 12, 16, 60,
            "Sit tall, pads inside knees. Control wide stretch outward, squeeze knees smoothly together and hold 1s.",
            "Machine busy? Do wide-stance Goblet Squat or Sumo Leg Press."
        ),

        // ==================== HAMSTRINGS ====================
        Exercise(
            "seated_leg_curl", "Seated Leg Curl", Muscle.HAMSTRINGS, "Stretched Hamstrings (Peak Hypertrophy)",
            mapOf(Muscle.HAMSTRINGS to 1.0, Muscle.CALVES to 0.15),
            listOf("leg_ext"), 4, 10, 15, 60,
            "Lock lap pad tight over thighs (90 deg hip flexion maximizes hamstring stretch). Curl heels deep under seat, slow 3s return.",
            "Combo machine busy? Swap to Lying Leg Curl or Dumbbell RDL."
        ),
        Exercise(
            "lying_leg_curl", "Lying Leg Curl", Muscle.HAMSTRINGS, "Knee-Flexion Hamstrings Isolation",
            mapOf(Muscle.HAMSTRINGS to 1.0, Muscle.CALVES to 0.15),
            listOf("leg_curl"), 4, 10, 15, 60,
            "Press hips hard into bench (zero butt lift), curl fully, slow 3s lower.",
            "Busy? Swap to Seated Leg Curl or Dumbbell RDL."
        ),
        Exercise(
            "db_rdl", "Dumbbell Romanian Deadlift", Muscle.HAMSTRINGS, "Hip-Hinge Hamstrings + Glutes",
            mapOf(Muscle.HAMSTRINGS to 1.0, Muscle.GLUTES to 0.65, Muscle.BACK to 0.20, Muscle.FOREARMS to 0.20),
            listOf("dumbbells"), 3, 8, 12, 75,
            "Soft knees locked at 15 deg, push hips straight back keeping bells shaved on thighs, stop mid-shin.",
            "Unsure of hinge? Use Lying Leg Curl or Smith RDL."
        ),
        Exercise(
            "smith_rdl", "Smith Machine RDL", Muscle.HAMSTRINGS, "Guided Hip-Hinge Hamstrings",
            mapOf(Muscle.HAMSTRINGS to 1.0, Muscle.GLUTES to 0.60, Muscle.BACK to 0.15),
            listOf("smith"), 3, 10, 12, 75,
            "Stand close to rail, push hips straight back with flat spine, squeeze glutes to stand.",
            "Swap to Lying Leg Curl if lower back fatigues."
        ),
        Exercise(
            "kb_single_leg_rdl", "Kettlebell Single-Leg RDL", Muscle.HAMSTRINGS, "Unilateral Hamstrings + Balance",
            mapOf(Muscle.HAMSTRINGS to 1.0, Muscle.GLUTES to 0.65, Muscle.CORE to 0.20),
            listOf("kettlebells"), 3, 10, 12, 60,
            "Kickstand back toe lightly for balance, hinge hips square to floor, feel deep hamstring pull.",
            "Balance annoying? Use Dumbbell RDL."
        ),
        Exercise(
            "kb_swing", "Kettlebell Swing", Muscle.HAMSTRINGS, "Explosive Posterior + Fat Burn",
            mapOf(Muscle.HAMSTRINGS to 0.85, Muscle.GLUTES to 0.85, Muscle.CORE to 0.30),
            listOf("kettlebells"), 3, 15, 20, 60,
            "Crisp hip hinge (NOT a squat). Snap glutes hard so bell floats effortlessly to chest height.",
            "Lower back feels it? Switch to Lying Leg Curl."
        ),

        // ==================== GLUTES ====================
        Exercise(
            "machine_glute_kickback", "Glute Kickback Machine", Muscle.GLUTES, "Glute Max Isolation (Rear Kick Stack)",
            mapOf(Muscle.GLUTES to 1.0, Muscle.HAMSTRINGS to 0.30, Muscle.CORE to 0.15),
            listOf("glute_kickback"), 3, 12, 16, 60,
            "Brace chest/hands firmly, keep torso locked (zero lower-back arch). Drive heel smoothly back and squeeze glute 1s at full extension.",
            "Kickback busy? Swap to Cable Pull-Through or Hip Abduction."
        ),
        Exercise(
            "hip_abduction", "Hip Abduction (Abductores)", Muscle.GLUTES, "Outer Glutes (Glute Medius)",
            mapOf(Muscle.GLUTES to 1.0),
            listOf("hip_abductor_adductor"), 3, 12, 16, 60,
            "Sit upright or lean slightly forward, pads outside knees. Push knees wide with control, pause 1s at peak.",
            "Machine busy? Do Glute Kickback Machine or Bulgarian Split Squat."
        ),
        Exercise(
            "cable_pullthrough", "Cable Pull-Through", Muscle.GLUTES, "Glutes + Hinge Stretch",
            mapOf(Muscle.GLUTES to 1.0, Muscle.HAMSTRINGS to 0.45),
            listOf("cables"), 3, 12, 15, 60,
            "Step forward from low rope pulley, hinge hips back letting rope pull through, snap upright.",
            "Cables busy? Use Glute Kickback Machine."
        ),
        Exercise(
            "bench_hip_thrust", "Dumbbell Hip Thrust", Muscle.GLUTES, "Glute Max Peak Contraction",
            mapOf(Muscle.GLUTES to 1.0, Muscle.HAMSTRINGS to 0.30, Muscle.QUADS to 0.20),
            listOf("bench_flat", "dumbbells"), 3, 12, 15, 75,
            "Shoulder blades on flat bench, chin tucked, drive heels down, full glute lock 1s at top.",
            "Dislike setup? Use Glute Kickback Machine or Cable Pull-Through."
        ),
        Exercise(
            "smith_hip_thrust", "Smith Machine Hip Thrust", Muscle.GLUTES, "Heavy Glute Overload",
            mapOf(Muscle.GLUTES to 1.0, Muscle.HAMSTRINGS to 0.30),
            listOf("smith", "bench_flat"), 3, 10, 14, 75,
            "Pad bar across hips, shins vertical at top, squeeze glutes hard without hyperextending spine.",
            "Swap to Glute Kickback Machine or Cable Pull-Through."
        ),

        // ==================== CORE ====================
        Exercise(
            "hanging_knee_raise", "Hanging Knee / Leg Raise", Muscle.CORE, "Lower Abs (Pelvic Tilt)",
            mapOf(Muscle.CORE to 1.0, Muscle.FOREARMS to 0.20),
            listOf("pullup_bar"), 3, 10, 15, 60,
            "Curl pelvis UP toward ribs (don't just swing hips). Slow lower with zero momentum.",
            "Grip tires? Use Decline Bench Crunch or Cable Crunch."
        ),
        Exercise(
            "decline_crunch", "Decline Bench Crunch", Muscle.CORE, "Upper/Mid Abs (Overloadable)",
            mapOf(Muscle.CORE to 1.0),
            listOf("bench_decline"), 3, 12, 18, 45,
            "Round spine actively curling ribcage toward hips; hold dumbbell on chest once >18 reps.",
            "Lower back pulls? Swap to Kneeling Cable Crunch."
        ),
        Exercise(
            "cable_crunch", "Kneeling Cable Crunch", Muscle.CORE, "Loaded Abs Hypertrophy",
            mapOf(Muscle.CORE to 1.0),
            listOf("cables"), 3, 12, 16, 45,
            "High rope beside ears, keep hips stationary, curl ribs down toward thighs like an accordion.",
            "Busy? Use Decline Bench Crunch or Plank."
        ),
        Exercise(
            "plank_hold", "RKC Plank (Reps = Seconds)", Muscle.CORE, "Deep Transverse Core",
            mapOf(Muscle.CORE to 1.0),
            listOf("bodyweight"), 3, 40, 60, 45,
            "Pull elbows toward toes while squeezing glutes hard -- much harder than a passive plank.",
            "Easy? Switch to Kneeling Cable Crunch or Hanging Knee Raise."
        ),

        // ==================== CALVES ====================
        Exercise(
            "seated_calf_raise", "Seated Calf Raise (Costurera)", Muscle.CALVES, "Soleus (Bent-Knee Calves)",
            mapOf(Muscle.CALVES to 1.0),
            listOf("seated_calf"), 4, 12, 20, 45,
            "Tuck knees firmly under pads with plates loaded in front. Drop heels into a deep 2s stretch, then push high onto toes and pause 1s.",
            "Costurera busy? Swap to Leg Press Calf Raise or Smith Standing Calf Raise."
        ),
        Exercise(
            "leg_press_calf", "Leg Press Calf Raise", Muscle.CALVES, "Gastrocnemius (Straight Knee)",
            mapOf(Muscle.CALVES to 1.0),
            listOf("leg_press"), 3, 14, 20, 45,
            "Balls of feet at bottom edge, pause 2s in deep stretch at bottom (key for calf growth), full push.",
            "Leg press busy? Do Smith Calf Raise."
        ),
        Exercise(
            "smith_calf_raise", "Smith Standing Calf Raise", Muscle.CALVES, "Gastrocnemius Heavy",
            mapOf(Muscle.CALVES to 1.0),
            listOf("smith"), 3, 14, 20, 45,
            "Stand on plate/step if available, 2s bottom stretch, explosive rise, 1s top squeeze.",
            "Smith busy? Do Single-Leg DB Calf Raise."
        ),
        Exercise(
            "db_calf_raise", "Single-Leg DB Calf Raise", Muscle.CALVES, "Unilateral Calves",
            mapOf(Muscle.CALVES to 1.0),
            listOf("dumbbells"), 3, 15, 20, 45,
            "Hold dumbbell one hand, brace wall with other, slow full stretch each rep.",
            "Want heavier load? Use Leg Press Calf Raise."
        )
    )

    fun allExercises(state: AppState): List<Exercise> = builtInExercises + state.customExercises

    fun enabledGearIds(state: AppState): Set<String> =
        state.equipment.filter { it.enabled }.map { it.id }.toSet()

    fun isAvailable(ex: Exercise, enabledGear: Set<String>): Boolean =
        ex.gearIds.isEmpty() || ex.gearIds.all { it in enabledGear || it == "bodyweight" }

    fun availableExercises(state: AppState): List<Exercise> {
        val gear = enabledGearIds(state)
        return allExercises(state).filter { isAvailable(it, gear) && it.id !in state.excludedExerciseIds }
    }

    fun machineBaseInfo(state: AppState, gearIds: List<String>): Pair<Double, String> {
        val map = state.equipment.associateBy { it.id }
        val gear = gearIds.mapNotNull { map[it] }
        val baseKg = gear.firstOrNull { it.baseWeightKg > 0.0 }?.baseWeightKg ?: 0.0
        val note = gear.firstOrNull { it.weightNote.isNotBlank() }?.weightNote ?: ""
        return baseKg to note
    }

    fun findById(state: AppState, id: String): Exercise? =
        allExercises(state).firstOrNull { it.id == id }

    fun gearNames(state: AppState, ids: List<String>): String {
        val map = state.equipment.associateBy { it.id }
        return ids.mapNotNull { map[it]?.name ?: if (it == "bodyweight") "Bodyweight" else null }
            .ifEmpty { listOf("Bodyweight") }
            .joinToString(" + ")
    }

    fun swapCandidates(state: AppState, current: Exercise, excludeIds: Set<String>): List<Exercise> =
        availableExercises(state).filter {
            it.primary == current.primary && it.id != current.id && it.id !in excludeIds
        }
}
