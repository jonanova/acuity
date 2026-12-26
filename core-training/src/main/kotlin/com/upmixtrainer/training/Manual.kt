package com.upmixtrainer.training

import com.upmixtrainer.media.BandRecording
import com.upmixtrainer.media.RECORDINGS

/** A piece of manual content. */
sealed interface ManualBlock {
    data class Paragraph(val text: String) : ManualBlock
    data class Heading(val text: String) : ManualBlock
    data class Bullets(val items: List<String>) : ManualBlock

    /** Advice set apart from the surrounding prose. */
    data class Tip(val text: String) : ManualBlock

    data class Table(val headers: List<String>, val rows: List<List<String>>) : ManualBlock
}

data class ManualSection(
    val id: String,
    val title: String,
    val blocks: List<ManualBlock>,
)

/** Top-level grouping in the help navigation. */
data class ManualChapter(
    val title: String,
    val sections: List<ManualSection>,
)

/**
 * The user manual.
 *
 * Kept as structured data rather than a document so the app can display it, so
 * it can be tested for completeness against the category registry, and so it
 * cannot quietly fall out of date when a category changes.
 *
 * The guidance is written for someone who has never been taught to listen.
 * Being told that 315 Hz sounds "hollow" is useless until you know what to
 * attend to and how to build the association, so the technique chapters come
 * before the category reference.
 */
object Manual {

    private fun p(text: String) = ManualBlock.Paragraph(text)
    private fun h(text: String) = ManualBlock.Heading(text)
    private fun b(vararg items: String) = ManualBlock.Bullets(items.toList())
    private fun tip(text: String) = ManualBlock.Tip(text)

    private val gettingStarted = ManualSection(
        id = "getting-started",
        title = "Getting started",
        blocks = listOf(
            p(
                "This trainer teaches critical listening: hearing what has changed in a " +
                    "piece of audio and being able to name it. You hear an unprocessed " +
                    "reference and a processed version, you say what was done, and the " +
                    "difficulty follows your accuracy.",
            ),
            h("Before your first session"),
            b(
                "Use wired headphones if you have them. Bluetooth codecs and speaker " +
                    "processing change what you hear, sometimes a lot, and you would be " +
                    "training on the artefacts rather than on the material.",
                "Run the channel check in Preferences, under Audio and devices. The out-of-phase test is the " +
                    "decisive one: it should sound wide with no centre. If it goes quiet, " +
                    "something is summing your channels to mono and every spatial exercise " +
                    "will be meaningless.",
                "Run the calibration. It measures what your setup and your ears can reach, " +
                    "so you are never asked to identify a 16 kHz cutoff you cannot hear.",
                "Load five to ten tracks you know well. You cannot notice that something " +
                    "has changed if you never knew how it sounded in the first place.",
            ),
            tip(
                "Set your listening level once, during calibration, then leave it alone. " +
                    "Changing volume between comparisons is the fastest way to fool " +
                    "yourself, because louder almost always sounds better.",
            ),
            h("Your first week"),
            p(
                "Start in Practice mode and stay there. Nothing is recorded, so you can " +
                    "try every category and be terrible at all of them without it showing " +
                    "up anywhere. Switch to Assessment when you want a number that means " +
                    "something.",
            ),
            p(
                "Begin with Low-pass ID and Band ID. They train frequency recognition, " +
                    "which is the foundation the spectral half of the tool is built on, and " +
                    "they are where progress is most obvious early on.",
            ),
        ),
    )

    private val howItWorks = ManualSection(
        id = "how-it-works",
        title = "How the training works",
        blocks = listOf(
            h("A and B"),
            p(
                "A is always the untouched reference. B is the processed version. " +
                    "Switching is instant and keeps the same position in the music, so the " +
                    "only thing that changes is the processing.",
            ),
            tip(
                "Switch quickly and often. The ear is far better at detecting a change " +
                    "than at judging an absolute quality, so several fast A/B swaps tell " +
                    "you more than listening to each side for thirty seconds. Long listens " +
                    "simply let your memory of the first one fade.",
            ),
            h("Levels and how you move between them"),
            p(
                "Each category has eight levels. Three correct answers in a row moves you " +
                    "up; two wrong in a row moves you down, and a wrong answer resets your " +
                    "streak. The bar under the level number shows how close you are.",
            ),
            p(
                "Every category keeps its own level, so being good at Band ID does not " +
                    "make the pan exercise harder. Your level is saved the moment it " +
                    "changes, so closing the app never costs you progress.",
            ),
            h("Practice and Assessment"),
            ManualBlock.Table(
                headers = listOf("", "Practice", "Assessment"),
                rows = listOf(
                    listOf("Scored on screen", "Yes", "Yes"),
                    listOf("Adapts difficulty", "Yes", "Yes"),
                    listOf("Hints when wrong", "Yes", "Yes"),
                    listOf("Saved to statistics", "No", "Yes"),
                    listOf("Changes your level", "No", "Yes"),
                ),
            ),
            h("Mixed and Focus"),
            p(
                "Mixed rotates categories every seven to ten trials. It is harder than " +
                    "drilling one thing, and that is the point: having to work out what " +
                    "kind of change you are hearing is the skill that transfers to real " +
                    "work, where nothing announces itself. Use Focus when one category " +
                    "needs attention.",
            ),
            h("Loudness compensation"),
            p(
                "Leave this on. Most processing changes loudness as a side effect, and " +
                    "louder is far easier to notice than different. With compensation on " +
                    "you are forced to hear the actual change rather than the level.",
            ),
        ),
    )

    private val learningFrequencies = ManualSection(
        id = "learning-frequencies",
        title = "Learning to hear frequencies",
        blocks = listOf(
            p(
                "Almost everyone finds this the hardest part at first, and almost everyone " +
                    "can learn it. Frequency recognition is not a gift, it is a vocabulary. " +
                    "You are learning to attach a name to a sensation you already perceive " +
                    "perfectly well but have never had to label.",
            ),
            h("Start with three anchors, not thirty"),
            p(
                "Trying to learn every third-octave band at once fails. Learn three " +
                    "landmarks first and place everything else relative to them.",
            ),
            ManualBlock.Table(
                headers = listOf("Anchor", "What it feels like", "Where you know it from"),
                rows = listOf(
                    listOf("100 Hz", "Chest, weight, the thump you feel", "Kick drum, bass guitar"),
                    listOf("1 kHz", "The middle, plain and neutral", "Telephone, test tone"),
                    listOf("10 kHz", "Air, sparkle, the top of a cymbal", "Hi-hat shimmer, 's' sounds"),
                ),
            ),
            p(
                "Once those three are solid, learn the octaves between them: 200 Hz, " +
                    "400 Hz, 2 kHz, 4 kHz. Only then start on third-octaves. The first " +
                    "three levels of Low-pass ID are built in exactly this order.",
            ),
            h("Attach frequencies to instruments"),
            p(
                "You already know what a kick drum and a hi-hat sound like. Frequencies " +
                    "are easier to remember as parts of instruments than as numbers.",
            ),
            ManualBlock.Table(
                headers = listOf("Range", "Boosted", "Cut", "Lives in"),
                rows = listOf(
                    listOf("20-40 Hz", "Rumble you feel more than hear", "Little missing on most systems", "Room noise, sub"),
                    listOf("40-80 Hz", "Boom, power", "Thin, gutless", "Kick, bass"),
                    listOf("80-160 Hz", "Full, weighty", "No foundation", "Bass, low toms"),
                    listOf("160-250 Hz", "Muddy, thick", "Clean but cold", "Guitar body, low vocal"),
                    listOf("250-500 Hz", "Boxy, like a cardboard box", "Hollow, no body", "Snare body, piano"),
                    listOf("500 Hz-1 kHz", "Honky, like cupped hands", "Scooped, distant", "Vocals, guitar"),
                    listOf("1-2 kHz", "Nasal, telephone-like", "Dull, no definition", "Vocal intelligibility"),
                    listOf("2-4 kHz", "Forward, hard, vocals push out", "Recessed, veiled", "Presence, attack"),
                    listOf("4-8 kHz", "Harsh, edgy, consonants bite", "Soft, sits back", "Sibilance, snare crack"),
                    listOf("8-12 kHz", "Sibilant, sharp", "Dark, dull transients", "Cymbals, breath"),
                    listOf("12-20 kHz", "Airy, glassy, open", "Closed in, no sparkle", "Air, room"),
                ),
            ),
            tip(
                "Learn the cuts as well as the boosts. Cuts are harder to hear and far " +
                    "more common in real work, which is why Band ID tests both.",
            ),
            h("Three techniques that work"),
            b(
                "Exaggerate first. At level 1, or in a Practice run, listen to the most " +
                    "extreme setting until you are sure of it, then work down. Learning a " +
                    "subtle difference before you know the obvious one is backwards.",
                "Hum it. If you can hum the pitch of the change you can usually find it on " +
                    "the answer list. This is how engineers ring out a PA, and the Feedback " +
                    "ring-out category trains it directly.",
                "Name before you choose. Say out loud what you heard - boxy, thin, harsh - " +
                    "before looking at the options. Choosing first makes you rationalise; " +
                    "naming first makes you listen.",
            ),
            tip(
                "Twenty focused minutes beats two distracted hours. Critical listening " +
                    "fatigues quickly, and once you are tired you are training the habit of " +
                    "guessing rather than the skill of hearing.",
            ),
        ),
    )

    private val learningSpace = ManualSection(
        id = "learning-space",
        title = "Learning to hear space",
        blocks = listOf(
            p(
                "The spatial categories - pan, delay, width - depend on the difference " +
                    "between your two ears. They are the categories most easily ruined by " +
                    "equipment, so run the Audio check first.",
            ),
            h("What to attend to"),
            b(
                "Find the centre first. Listen to A and locate the middle of the image, " +
                    "usually a lead vocal or a kick drum, then ask which way it moves in B.",
                "Follow one element, not the whole mix. A single centred voice tells you " +
                    "far more than trying to judge everything at once.",
                "For width, listen to the edges rather than the centre. Width changes show " +
                    "in reverb tails and doubled parts, not in the lead vocal.",
                "For delay, remember the image pulls toward the ear that hears it first, " +
                    "which is the opposite of the channel being delayed.",
            ),
            tip(
                "Below about one millisecond a delay produces no echo at all, only a shift " +
                    "in position. If you listen for an echo at those settings you will hear " +
                    "nothing and conclude the exercise is broken.",
            ),
            p(
                "If your calibration shows a notable difference between your ears, expect " +
                    "these categories to be harder, and know it is not a failure of skill. " +
                    "Asymmetric hearing genuinely shifts the perceived centre.",
            ),
        ),
    )

    private val learningDynamics = ManualSection(
        id = "learning-dynamics",
        title = "Learning to hear level and time",
        blocks = listOf(
            p(
                "Dynamics is the category people find least intuitive, because compression " +
                    "does not change the sound so much as the shape of it.",
            ),
            h("Listen between the notes"),
            p(
                "Compression shows in what happens after a loud hit, not during it. The " +
                    "attack of a snare sounds much the same; the tail behind it, and how " +
                    "quickly the quiet parts come back up, is where the ratio lives.",
            ),
            b(
                "Pick a passage with clear hits and gaps. Sustained material hides " +
                    "compression almost completely, which is why the trainer starts these " +
                    "questions in a transient-rich part of your track.",
                "Listen for the room or reverb behind the instruments getting louder. That " +
                    "is the most reliable cue at moderate ratios.",
                "Listen for pumping: the whole mix breathing in time with the loudest part.",
            ),
            tip(
                "Loudness is compensated, so the compressed version will not be louder. If " +
                    "you judge by level you will get these wrong every time.",
            ),
        ),
    )

    private data class CategoryGuide(
        val categoryId: String,
        val whatItTrains: String,
        val listenFor: List<String>,
        val commonMistake: String,
        val howToImprove: String,
    )

    private val guides = listOf(
        CategoryGuide(
            "cat01-lowpass",
            "Hearing where the top end has been cut away, and naming the cutoff.",
            listOf(
                "How much air and cymbal shimmer has gone",
                "Whether consonants and 's' sounds are still crisp",
                "Whether the sound is merely dull, or muffled as if behind a door",
            ),
            "Guessing too high, because missing air is obvious but missing presence is " +
                "not. If vocals have lost clarity, the cutoff is lower than you think.",
            "Work at level 1 until the three options are unmistakable. Learn the " +
                "difference between lost sparkle and lost speech clarity before moving on.",
        ),
        CategoryGuide(
            "cat02-highpass",
            "Hearing where the bottom end has been removed, and naming the cutoff.",
            listOf(
                "Whether only deep rumble has gone, or the weight with it",
                "Whether the kick still has a thump or only a click",
                "Whether the sound has become small and boxy, which means a high cutoff",
            ),
            "Guessing too low. Small speakers play little below 100 Hz, so less seems to be " +
                "missing than really is.",
            "Use material with real low content. A solo instrument with no bass makes the " +
                "lower half of this ladder unanswerable.",
        ),
        CategoryGuide(
            "cat03-band-id",
            "Naming which band has been boosted or cut. The core skill for EQ.",
            listOf(
                "The character words from the frequency table: boomy, boxy, honky, nasal, harsh, airy",
                "Which instrument changed most, then where that instrument lives",
                "Whether the region moved forward (boost) or back (cut)",
            ),
            "Getting the band right and the direction wrong. A boost pushes a region " +
                "forward, a cut pulls it back. Ask which version has more energy there, " +
                "not merely which sounds different.",
            "This is the category most worth drilling. Levels 1 and 2 use two far-apart " +
                "bands; stay there until both boosts and cuts are automatic.",
        ),
        CategoryGuide(
            "cat06-interchannel-level",
            "Hearing how far the image has moved left or right.",
            listOf(
                "Where the centre of the image sits, not how loud anything is",
                "A single centred element such as a lead vocal",
                "At small settings, a pull rather than a move",
            ),
            "Hearing more movement than there is. Small level differences shift the " +
                "phantom centre without moving the whole mix.",
            "Check your setup first. If the out-of-phase test collapses, this category " +
                "cannot work at all.",
        ),
        CategoryGuide(
            "cat07-interchannel-delay",
            "Hearing interchannel time differences, the precedence effect.",
            listOf(
                "Above about 3 ms, a distinct slap echo",
                "Between 0.5 and 3 ms, smearing and a loss of focus rather than an echo",
                "Below about 0.5 ms, pure position: the image leans, with no echo at all",
            ),
            "Listening for an echo at settings where there is none, then concluding that " +
                "nothing is happening.",
            "Learn the three regimes above as separate sounds. They are genuinely " +
                "different phenomena that happen to share one control. The ladder starts at " +
                "100 ms, where the delay is plainly a repeat, and works inwards.\n\n" +
                "Expect the middle to be the hardest part, not the end. Between about 1 and " +
                "10 ms there is no echo to count and no clear position to read, only the " +
                "colour the comb filtering adds, and that changes with the material. The " +
                "shortest delays are easier in one sense: the image leans, which is an " +
                "immediate cue, which is why the last two rungs ask only whether anything " +
                "moved rather than by how much.",
        ),
        CategoryGuide(
            "cat08-width",
            "Judging how wide the stereo image is.",
            listOf(
                "How far ambience and reverb extend beyond the speakers",
                "Whether doubled guitars or backing vocals have pulled inward",
                "Mono: everything collapses to a point between your ears",
            ),
            "Judging the lead vocal, which barely moves. Width lives in the side content, " +
                "so listen to what is not in the middle.",
            "Use material with real stereo content. A near-mono recording makes this " +
                "category almost impossible.",
        ),
        CategoryGuide(
            "cat13-dynamics",
            "Recognising compression and estimating the ratio.",
            listOf(
                "What happens between hits, not during them",
                "Room and reverb rising behind the instruments",
                "Pumping: the mix breathing with the loudest element",
            ),
            "Judging by loudness. Levels are compensated, so the compressed version is " +
                "not louder; it merely moves less.",
            "Start at level 1, where the choice is between gentle and crushed. Learn what " +
                "heavy compression does before trying to grade it.",
        ),
        CategoryGuide(
            "attr-bright-dull",
            "Naming the direction of a high-frequency tilt.",
            listOf(
                "Cymbals and hi-hats: more shimmer or less",
                "Breath and 's' sounds in vocals",
                "The sense of air and openness around the mix",
            ),
            "Judging the whole tonal balance. At small settings only the top octave changes.",
            "Pick one bright element and follow only that between A and B.",
        ),
        CategoryGuide(
            "attr-full-thin",
            "Naming the direction of a low-frequency tilt.",
            listOf(
                "Weight and body in bass and low vocals",
                "Whether the sound has become lighter and smaller",
                "Warmth rather than deep bass: this shelf sits around 250 Hz",
            ),
            "Listening for deep bass. The change is in body and warmth, higher up than " +
                "most people expect.",
            "Compare against a reference you know well. Fullness is relative, so " +
                "unfamiliar material makes it much harder.",
        ),
        CategoryGuide(
            "attr-coloured",
            "Detecting resonances: the signature of a poor room or a bad driver.",
            listOf(
                "Certain notes jumping out or hollowing while others do not",
                "Tone changing as the music changes pitch",
                "A nasal or hollow quality that comes and goes",
            ),
            "Listening to one chord. Narrow resonances only show on the notes that happen " +
                "to land on them, so listen across a whole phrase.",
            "This is the skill that tells you a room is wrong rather than a mix. At the " +
                "hardest levels the task becomes which of the two has it.",
        ),
        CategoryGuide(
            "attr-reverberant",
            "Judging how much reverberation has been added.",
            listOf(
                "What happens after each note stops",
                "A sense of space around instruments rather than an audible tail",
                "The gaps between phrases, where a small tail is exposed",
            ),
            "Listening during the notes. A busy passage hides a small tail completely.",
            "The value is a wet/dry mix percentage, so a bigger number always means more " +
                "reverberant.",
        ),
        CategoryGuide(
            "attr-noisy",
            "Detecting a noise floor under the programme.",
            listOf(
                "A steady hiss that does not follow the music",
                "The quietest passages and fades, where noise is exposed",
                "Whether the hiss persists through a gap",
            ),
            "Mistaking bright programme content for noise. Noise is steady; music is not.",
            "The value is how far the noise sits below the programme, so a bigger number " +
                "means a cleaner signal. Every step can be heard at an ordinary volume in a " +
                "quiet room, so leave the volume where it is and look for the gaps.",
        ),
        CategoryGuide(
            "attr-hum",
            "Detecting mains hum, the classic installation fault.",
            listOf(
                "A steady low buzz at a fixed pitch",
                "Harmonics as well as the fundamental: real hum buzzes rather than tones",
                "Gaps between phrases",
            ),
            "Confusing a sustained bass note with hum. Hum never changes pitch and never " +
                "stops.",
            "Learn what 50 Hz and its harmonics sound like on your own system and you will " +
                "recognise it instantly in a venue. On small speakers you hear only the " +
                "harmonics, which is enough.",
        ),
        CategoryGuide(
            "live-feedback-notch",
            "Naming the frequency of acoustic feedback quickly enough to act.",
            listOf(
                "A pitch emerging out of the programme and growing",
                "A tone that continues through gaps in the music",
                "Low boom, wooden honk, hard nasal ring or thin whistle: the four regions",
            ),
            "Waiting too long. This category is timed because ringing out is a speed " +
                "skill: you have seconds before the audience notices.",
            "Hum the pitch before you look at the options. Then audition your answer: a " +
                "notch on the wrong band leaves the system howling, exactly as on a real " +
                "console.",
        ),
        CategoryGuide(
            "live-room-modes",
            "Hearing which low frequency a room is ringing at, from 80 Hz up, where small " +
                "speakers still play.",
            listOf(
                "One bass note far louder than the notes either side of it",
                "That note hanging on after the rest of the bass has stopped",
                "Whether the boom moves with the music or stays on one pitch",
                "Sustained material rather than transients: modes need time to build",
            ),
            "Judging the bass as a whole. A room mode is not too much bass, it is one pitch " +
                "behaving differently from its neighbours. If every low note is loud, that is " +
                "tuning or placement, not a mode.",
            "Sing or hum the note that booms before you look at the options, then find it on " +
                "the list. Measuring the room is a job for a microphone and a sweep; what this " +
                "trains is walking in and knowing roughly where the problem is before you open " +
                "a laptop.",
        ),
        CategoryGuide(
            "live-stage-wash",
            "Noticing how many open microphones are costing you the mix.",
            listOf(
                "Hollowness: the comb filtering from several arrivals of the same sound",
                "Distance, as though the source moved away from the microphone",
                "Consonants blurring, which goes before the tone changes",
                "How much harder the channel is to place in the mix",
            ),
            "Waiting for it to sound wrong. Stage wash never sounds broken, it just sounds " +
                "worse, and the usual reaction is to reach for EQ on a channel that is not the " +
                "problem.",
            "This is the 3:1 rule by ear. The step from two mics to three is far more audible " +
                "than from five to six, so do not expect the difference to scale. On a real show, " +
                "muting what is not in use buys back both clarity and gain before feedback.",
        ),
        CategoryGuide(
            "dyn-distortion",
            "Telling a system that is loud from one that is breaking up.",
            listOf(
                "Cymbals and hi-hats losing air and gaining a fine grit",
                "The leading edge of drum hits flattening off",
                "Sustained notes hardening rather than blooming",
                "A general edginess that makes you want to turn it down",
            ),
            "Using loudness as the cue. Clipping makes things louder, and louder is reliably " +
                "preferred, so an undriven system can sound worse than a driven one until the " +
                "levels are matched. They are matched here, deliberately.",
            "Stated as decibels into clipping, because that is what a meter shows and what you " +
                "act on. Total harmonic distortion is only properly defined for a sine wave; on " +
                "music it depends on the programme as much as the processing. Start at the top " +
                "of the ladder where it is obvious, and learn the character before trying to " +
                "grade the amount.",
        ),
        CategoryGuide(
            "dyn-level-match",
            "Judging a level difference, and which way it goes.",
            listOf(
                "Direction first: louder or quieter, before any attempt at a number",
                "Sustained passages, where a level change is easiest to hear",
                "Whether anything other than level changed, which would mean you are hearing tone",
            ),
            "Believing you are better at this than you are. Most engineers are reliable to " +
                "about a decibel on programme material and are confident well below that.",
            "This is the skill every other category depends on. Louder is reliably preferred, " +
                "so an ear that cannot detect a small level difference will hear it as an " +
                "improvement, which is exactly why every other exercise here compensates " +
                "loudness. Use a step you are sure of as a ruler rather than guessing in the " +
                "abstract.",
        ),
        CategoryGuide(
            "live-mix-balance",
            "Setting a balance where every instrument is clearly audible.",
            listOf(
                "Each instrument in turn, as a checklist: can you hear it at all?",
                "Whether anything is masking something else, rather than just being loud",
                "The parts that are quietest to begin with, which vanish first",
                "Kick against bass, and snare against everything, which is where a " +
                    "balance is usually won or lost",
            ),
            "Trying to match a loudness. Overall level is not the task and is not " +
                "scored: a mix that is right but three decibels louder everywhere is a " +
                "right mix. Only the relationships between channels are your work.",
            "The faders have no unit on purpose: the correct settings are an uneven set " +
                "of numbers that mean nothing on their own, and they move from question to " +
                "question, so there is nothing to read off and nothing to memorise.\n\n" +
                "You are scored on your worst channel, not your average. A mix is only as " +
                "good as the part nobody can hear, and an average would let one buried " +
                "instrument hide behind several well-placed ones.\n\n" +
                "Everything is measured against one anchor channel, the way you build a mix " +
                "on a console: the kick goes where it belongs first, then every other " +
                "fader is set against it. After committing you see how far each channel " +
                "ended from the reference, in decibels relative to that anchor, so " +
                "\"the cymbals are 5 dB shy\" is directly actionable. If the kick itself is " +
                "the one that is out, it is named, and measured against the other channels.\n\n" +
                "The band is real, and the reference comes from its own mix of the song. The " +
                "cymbals are the two microphones above the drum kit, so they carry a little of " +
                "the kick and the snare too.\n\n" +
                "Treat the reference as one good balance rather than the only one. " +
                "Mixing is a judgement, and the tolerance reflects that; what the " +
                "exercise can tell you reliably is when something is missing.",
        ),
        CategoryGuide(
            "live-mix-check",
            "Hearing which part of a mix is wrong: the vocals, the instruments, the drums or the reverb.",
            listOf(
                "The singer first: can you follow every word without leaning in?",
                "Kick and snare: do they push the song, or poke out of it?",
                "Bass and guitar: do they carry the singer or crowd them?",
                "The gaps: what is left in the air just after a word or a snare hit stops?",
            ),
            "Calling a distant vocal too quiet when it is really too wet. Both push the " +
                "singer back, but only reverb blurs the ends of the words.",
            "The answers tell you whether to look for a part that is too loud or for one " +
                "that is too quiet. Every version is matched in loudness, so when one part " +
                "is too loud, all the others sit a little lower. Go through the parts one at " +
                "a time and find the one that moved against the rest.\n\n" +
                "The last two levels hide the balanced mix until you answer, because a real " +
                "mix has nothing to compare against. The balance taught here puts vocals at " +
                "about -3, instruments at -5.5, drums at -7.5 and reverb at -14 LU against " +
                "the whole mix. It is a common starting point and not a law: genres differ.",
        ),
    )

    private fun guideSection(guide: CategoryGuide): ManualSection {
        val entry = CategoryRegistry.entry(guide.categoryId)
        val exercise = entry.exercise

        val blocks = mutableListOf<ManualBlock>()
        blocks += p(guide.whatItTrains)

        if (exercise != null) {
            // Read from the exercise itself so the manual cannot drift from the
            // ladder it describes.
            blocks += h("In this exercise")
            blocks += b(
                "The reference is labelled \"${exercise.referenceLabel}\" and the " +
                    "processed version \"${exercise.processedLabel}\".",
                "${exercise.levels.size} levels, from \"${exercise.levels.first().name}\" " +
                    "up to \"${exercise.levels.last().name}\".",
                when {
                    exercise.asksAboutLoudness -> "Loudness is the question here, so it is not compensated."
                    exercise.taskTypeFor(exercise.levels.first()) == TaskType.MATCH -> "You set a control here instead of choosing an answer."
                    else -> "Both versions are equally loud on the recording that is playing, so level is not a usable cue."
                },
            )
        }

        blocks += h("What to listen for")
        blocks += ManualBlock.Bullets(guide.listenFor)
        blocks += h("The usual mistake")
        blocks += p(guide.commonMistake)
        blocks += h("How to improve")
        blocks += p(guide.howToImprove)

        return ManualSection(
            id = "category-${guide.categoryId}",
            title = "${entry.number}. ${entry.workingTitle}",
            blocks = blocks,
        )
    }

    private val aboutMaterial = ManualSection(
        id = "material",
        title = "Choosing programme material",
        blocks = listOf(
            p(
                "The app ships with a built-in set - seven short excerpts of real " +
                    "recordings (speech, voice and guitar, a funk groove, two bands, an " +
                    "electronic track and a dense mix) - so it works immediately. That set " +
                    "is a starting point, not a destination.",
            ),
            h("Use your own music"),
            p(
                "Load five to ten tracks you know intimately. The skill being trained is " +
                    "noticing that something has changed, and you can only notice that on " +
                    "material whose correct sound you already carry in your head.",
            ),
            b(
                "Choose tracks you have heard hundreds of times, not tracks you believe " +
                    "are well recorded.",
                "Cover a range: something sparse, something dense, something with a real " +
                    "stereo image, something with voice.",
                "Five to ten is the useful range. With fewer you start recognising the " +
                    "passage instead of the processing.",
            ),
            h("Which track a question uses"),
            p(
                "Each question picks a track at random. Your own tracks are used for every " +
                    "exercise, except Mix balance and Mix check, which mix a real band themselves. " +
                    "Of the built-in recordings, each exercise uses only those on which its " +
                    "effect can be heard: noise and hum on speech and on voice with guitar, for " +
                    "example, and width never on a mono one.",
            ),
            h("Where questions start in a track"),
            p(
                "Each question starts at a point where the effect can actually be heard. " +
                    "A compressor is inaudible on a sustained pad and a 16 kHz filter is " +
                    "inaudible on a bass solo, so each file is analysed once and a " +
                    "suitable passage chosen rather than a purely random one.",
            ),
            h("A note on copyright"),
            p(
                "The built-in recordings are shared under licences that allow " +
                    "redistribution, and are credited under About and disclaimer. A " +
                    "recording being free to download does not make it free to " +
                    "redistribute, which is why no others are bundled. Anything you load " +
                    "stays on your machine.",
            ),
        ),
    )

    private val troubleshooting = ManualSection(
        id = "troubleshooting",
        title = "When something seems wrong",
        blocks = listOf(
            h("A and B sound identical"),
            p(
                "At the higher levels they nearly do, and that is the exercise. If it " +
                    "happens at level 1, run the Audio check: a summed or mono output makes " +
                    "every spatial category silent.",
            ),
            h("Panning does nothing"),
            p(
                "If your interface meters show a level difference but the speakers do not, " +
                    "something after the app is summing left and right. The out-of-phase " +
                    "test confirms it: on a correct stereo path it is wide and diffuse, on " +
                    "a summed path it nearly disappears.",
            ),
            h("I cannot hear the highest options"),
            p(
                "Run the calibration. It measures each ear separately and stops offering " +
                    "options outside what your setup can reach. Loss at the top is very " +
                    "common and is nothing to work around by guessing.",
            ),
            h("My score dropped and I do not know why"),
            p(
                "Check whether you were promoted. A level change makes the next questions " +
                    "harder, and a dip straight afterwards is normal. The Progress view " +
                    "shows accuracy per level, which separates getting worse from working " +
                    "at a harder level.",
            ),
            h("I want to experiment without consequences"),
            p("Switch to Practice. Nothing is recorded and your level is left alone."),
        ),
    )

    private val about = ManualSection(
        id = "about",
        title = "About and disclaimer",
        blocks = listOf(
            p("${AppInfo.NAME}, version ${AppInfo.VERSION}."),
            p(AppInfo.CREDIT),
            h("Independence"),
            p(AppInfo.INDEPENDENCE_NOTICE),
            h("Hearing safety"),
            p(AppInfo.HEARING_SAFETY_NOTICE),
            tip(
                "If you have to raise the level to hear a difference, stop and take a " +
                    "break instead. Fatigued ears need more level to hear the same thing, " +
                    "which is how a comfortable session becomes a damaging one.",
            ),
            h("What the scores mean"),
            p(AppInfo.ACCURACY_NOTICE),
            h("Material and privacy"),
            p(AppInfo.MATERIAL_NOTICE),
            p(
                "The recordings are short excerpts, converted to 48 kHz and level-matched. " +
                    "The artists do not endorse this app.",
            ),
            ManualBlock.Bullets(
                RECORDINGS.map {
                    "${it.title}, by ${it.artist}. Licence: ${it.licence} (${it.licenceUrl}). " +
                        "Source: ${it.sourceUrl}"
                } + (
                    "${BandRecording.TITLE}, by ${BandRecording.ARTIST}, on separate channels. " +
                        "Licence: ${BandRecording.LICENCE} (${BandRecording.LICENCE_URL}). " +
                        "Source: ${BandRecording.SOURCE_URL}"
                    ),
            ),
            p(
                "Mix balance and Mix check use three passages of ${BandRecording.TITLE}, cut into loops, " +
                    "and mix them anew. These passages and mixes are under the same licence.",
            ),
            h("Warranty"),
            p(AppInfo.WARRANTY_NOTICE),
        ),
    )

    /** The manual, in reading order. */
    val chapters: List<ManualChapter> by lazy {
        listOf(
            ManualChapter(
                title = "Start here",
                sections = listOf(gettingStarted, howItWorks, aboutMaterial),
            ),
            ManualChapter(
                title = "Learning to listen",
                sections = listOf(learningFrequencies, learningSpace, learningDynamics),
            ),
            ManualChapter(
                title = "The exercises",
                sections = guides
                    .filter { runCatching { CategoryRegistry.entry(it.categoryId) }.isSuccess }
                    .map(::guideSection),
            ),
            ManualChapter(
                title = "Help",
                sections = listOf(troubleshooting, about),
            ),
        )
    }

    val sections: List<ManualSection> by lazy { chapters.flatMap { it.sections } }

    fun section(id: String): ManualSection? = sections.firstOrNull { it.id == id }

    /** The manual page for a category, used by the in-session help button. */
    fun forCategory(categoryId: String): ManualSection? = section("category-$categoryId")

    /** Category ids that have written guidance. */
    val documentedCategories: Set<String> = guides.map { it.categoryId }.toSet()
}





