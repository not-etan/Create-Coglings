package net.coglings.music;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** The tunes that Coglings hum at work, each made into a whole piece for the street organ. */
public final class WorkTunes {
    private WorkTunes() {}

    /** By the name of the jukebox song. */
    public static final Map<String, Supplier<Barrel>> ALL = new LinkedHashMap<>();
    static {
        ALL.put("keep_in_step", WorkTunes::keepInStep);
        ALL.put("heave_brass_heave", WorkTunes::heaveBrassHeave);
        ALL.put("waterwheel_waltz", WorkTunes::waterwheelWaltz);
        ALL.put("the_loose_screw", WorkTunes::theLooseScrew);
        ALL.put("last_lamp_lit", WorkTunes::lastLampLit);
    }

    /** A march in G, two beats to a second: the steady walk up and down. */
    private static Barrel keepInStep() {
        String tune = "G4 - A4 B4 D5 - B4 - | C5 B4 A4 - G4 - . . | G4 - A4 B4 D5 - B4 - | C5 B4 A4 G4 A4 - - . | G4 - A4 B4 D5 - E5 - | D5 B4 C5 A4 B4 - G4 - | C5 - B4 A4 B4 - G4 - | A4 - F#4 - G4 - . .";
        String below = "D4 - F#4 G4 B4 - G4 - | A4 G4 F#4 - D4 - . . | D4 - F#4 G4 B4 - G4 - | A4 G4 E4 E4 F#4 - - . | D4 - F#4 G4 G4 - C5 - | B4 G4 A4 F#4 G4 - D4 - | E4 - G4 E4 G4 - E4 - | F#4 - D4 - D4 - . .";
        String chords = "G | D7 G | G | Am D7 | G C | D7 G | Am Em | D7 G";
        String middle = "E4 - G4 B4 E5 - D5 - | C5 - B4 A4 B4 - - . | A4 - C5 E5 D5 - C5 - | B4 - A4 G4 B4 - - . | E4 - G4 B4 E5 - F#5 - | G5 - F#5 E5 D5 - B4 - | C5 D5 C5 B4 A4 - C5 - | B4 - A4 - D5 - - -";
        Roll r = new Roll(250, 8);
        r.clock(0, 40, 62, 2);
        r.beat(Voice.DRUM, 0, 2, 52, 40, "x . . . o . . .").beat(Voice.DRUM, 2, 34, 66, 40, "x . . . o . . .").beat(Voice.DRUM, 12, 24, 60, 64, ". . x . . . x o");
        // the way there
        r.pump(Voice.BASS, Voice.REED, 1, 74, 40, "r . c . f . c .", "G | G | D7");
        r.line(Voice.COMB, 2, 66, "G5 . D5 . B4 . D5 . | F#5 . D5 . A4 . D5 .");
        r.line(Voice.PIPE, 4, 92, tune).pump(Voice.BASS, Voice.REED, 4, 82, 46, "r . c . f . c .", chords);
        // the comb runs along beside it
        r.line(Voice.COMB, 12, 84, "G4 B4 A4 B4 D5 B4 G5 D5 | C5 B4 A4 F#4 G4 B4 D5 . | G4 B4 A4 B4 D5 B4 G5 D5 | C5 B4 A4 G4 A4 D5 F#5 A5 | G5 D5 B4 D5 E5 G5 E5 C5 | D5 B4 C5 A4 B4 D5 G5 D5 | C5 E5 B4 A4 B4 E5 G4 B4 | A4 C5 F#4 A4 G4 - . .");
        r.line(Voice.PIPE, 12, 62, "D4 - - - G4 - - - | F#4 - - - G4 - - - | D4 - - - G4 - - - | E4 - - - F#4 - - - | G4 - - - G4 - - - | F#4 - - - G4 - - - | E4 - - - E4 - - - | D4 - C4 - B3 - . .");
        r.pump(Voice.BASS, Voice.REED, 12, 82, 40, "r . c . f . c .", chords);
        // over the hill, in the shade
        r.line(Voice.REED, 20, 96, middle).pump(Voice.BASS, Voice.COMB, 20, 80, 44, "r . c . f . c c", "Em | Am Em | Am D7 | G | Em | C G | Am D7 | G D7");
        r.line(Voice.PIPE, 24, 46, "B3 - - - G4 - F#4 - | E4 - - - D4 - - - | E4 - - - F#4 - - - | G4 - - - F#4 - - -");
        // home again, all together
        r.line(Voice.PIPE, 28, 94, tune).line(Voice.PIPE, 28, 58, below).pump(Voice.BASS, Voice.REED, 28, 88, 46, "r . c . f . c .", chords);
        r.line(Voice.COMB, 28, 60, ". . B5 . . . G5 . | . . F#5 . G5 . D6 . | . . B5 . . . G5 . | . . C6 . A5 . F#5 . | . . B5 . . . C6 . | . . A5 . G5 . B5 . | . . E5 . . . G5 . | F#5 . A5 . G5 . G6 .");
        r.line(Voice.PIPE, 36, 88, "C5 - B4 A4 D5 - F#4 - | G4 - - - D4 - - -").pump(Voice.BASS, Voice.REED, 36, 80, 42, "r . c . f . c .", "Am D7 | G | G");
        r.line(Voice.COMB, 38, 64, "G5 . D5 . B4 . D5 . | G4+G5 . . . . . . .").line(Voice.BASS, 39, 84, "G2 - - - . . . .").line(Voice.REED, 39, 46, "G3+B3+D4 - - . . . . .");
        return r.barrel(900);
    }

    /** One calls, the others answer: a hauling song in E minor. */
    private static Barrel heaveBrassHeave() {
        String call = "E4 E4 . G4 B4 - - - | A4 - G4 F#4 E4 - - . | . . . . . . . . | . . . . . . . . | E4 E4 . G4 B4 - - - | C5 - B4 A4 B4 - - . | . . . . . . . . | . . . . . . . .";
        String answer = ". . . . . . . . | . . . . . . . . | B4 - B4 - A4 G4 F#4 - | E4 - - - E4 - . . | . . . . . . . . | . . . . . . . . | D5 - B4 - A4 G4 F#4 - | E4 - - - E4 - . .";
        String under = ". . . . . . . . | . . . . . . . . | G4 - G4 - F#4 E4 D4 - | B3 - - - B3 - . . | . . . . . . . . | . . . . . . . . | B4 - G4 - F#4 E4 D4 - | B3 - - - B3 - . .";
        String chorus = "G4 - A4 - B4 - D5 - | E5 - D5 B4 D5 - - . | C5 - B4 A4 B4 - G4 - | F#4 - G4 A4 F#4 - - . | G4 - A4 - B4 - D5 - | E5 - D5 B4 D5 - - . | C5 B4 A4 G4 F#4 - D#4 - | E4 - - - E4 - . .";
        String third = "D4 - F#4 - G4 - B4 - | C5 - B4 G4 B4 - - . | A4 - G4 F#4 G4 - E4 - | D4 - E4 F#4 D#4 - - . | D4 - F#4 - G4 - B4 - | C5 - B4 G4 B4 - - . | A4 G4 F#4 E4 D#4 - B3 - | B3 - - - B3 - . .";
        String verse = "Em | D Em | G D | Em | Em | Am Em | G D | Em", refrain = "G | C G | Am Em | D B7 | G | C G | Am B7 | Em";
        Roll r = new Roll(200, 8);
        // the winch: a heavy beat, and the pawl that drops into its wheel
        r.beat(Voice.DRUM, 0, 48, 84, 38, "x . . . o . . .").beat(Voice.TICK, 0, 48, 84, 48, ". . . . x . . .").beat(Voice.TICK, 0, 48, 46, 76, "o . o . . . o o");
        r.line(Voice.BASS, 0, 80, "E2 - - . B2 - - . | E2 - - . B2 - D3 - | E2 - - . B2 - - . | E2 - - . B2 - D3 -").pad(Voice.REED, 2, 30, 52, "E5 | E5");
        r.line(Voice.REED, 4, 100, call).line(Voice.PIPE, 4, 92, answer).pump(Voice.BASS, Voice.COMB, 4, 84, 40, "r . . c f . c .", verse).pad(Voice.REED, 4, 22, 52, "E5 | E5 | G5 D5 | E5 | E5 | A5 E5 | G5 D5 | E5");
        r.line(Voice.PIPE, 12, 94, chorus).pump(Voice.BASS, Voice.REED, 12, 86, 44, "r . c . f . c .", refrain).beat(Voice.DRUM, 12, 8, 52, 64, ". . x . . . x .");
        // the second verse, with more hands
        r.line(Voice.REED, 20, 100, call).line(Voice.PIPE, 20, 94, answer).line(Voice.PIPE, 20, 74, under).pump(Voice.BASS, Voice.COMB, 20, 84, 38, "r . . c f . c .", verse);
        r.line(Voice.COMB, 20, 72, ". . . . . . B5 G5 | . . . . . . B4 E5 | . . . . . . . . | . . B5 A5 G5 F#5 E5 . | . . . . . . B5 G5 | . . . . . . E5 G5 | . . . . . . . . | . . B5 A5 G5 F#5 E5 .");
        // a breath: only the wheel turns
        r.arp(Voice.COMB, 28, 74, 64, "5 4 3 2 1 2 3 4", "Em | D | C | B7 | Em | D | C | B7").root(28, 78, "Em | D | C | B7 | Em | D | C | B7");
        r.line(Voice.PIPE, 32, 72, "G4 - - - B4 - - - | A4 - - - F#4 - - - | G4 - - - E4 - - - | D#4 - - - F#4 - A4 -").line(Voice.REED, 32, 44, "B3 - - - G4 - - - | F#4 - - - D4 - - - | E4 - - - C4 - - - | B3 - - - D#4 - F#4 -");
        // and once more with everyone
        r.line(Voice.PIPE, 36, 96, chorus).line(Voice.PIPE, 36, 64, third).line(Voice.COMB, 36, 60, 0.9, 12, chorus).pump(Voice.BASS, Voice.REED, 36, 90, 46, "r . c . f . c .", refrain).beat(Voice.DRUM, 36, 8, 58, 64, ". . x . . . x o");
        r.line(Voice.PIPE, 44, 92, "D5 - B4 - A4 G4 F#4 - | E4 - - - B3 - . . | D5 - B4 - A4 G4 F#4 - | E4 - - - - - . .").line(Voice.REED, 44, 60, "B4 - G4 - F#4 E4 D4 - | B3 - - - G3 - . . | B4 - G4 - F#4 E4 D#4 - | B3+E4 - - - - - . .");
        r.pump(Voice.BASS, Voice.COMB, 44, 86, 40, "r . c . f . c .", "G D | Em | G B7").line(Voice.BASS, 47, 88, "E2 - - - - - . .").line(Voice.COMB, 47, 60, "E5 . . . B5 . E6 .");
        return r.barrel(700);
    }

    /** Three steps to the round, in F. */
    private static Barrel waterwheelWaltz() {
        String tune = "F4 A4 C5 - A4 - | Bb4 D5 C5 A4 - - | G4 Bb4 A4 - F4 - | G4 - - - C4 - | F4 A4 C5 - A4 - | Bb4 D5 F5 - D5 - | C5 Bb4 A4 - G4 - | F4 - - - . . | A4 C5 F5 - C5 - | D5 F5 E5 D5 - - | G4 Bb4 D5 - Bb4 - | C5 - - Bb4 A4 G4 | F4 A4 C5 - A4 - | Bb4 D5 F5 - D5 - | C5 - E4 - G4 - | F4 - - - . .";
        String chords = "F | F | Gm | C7 | F | Bb | C7 | F | F | Bb | Gm | C7 | F | Bb | C7 | F";
        String other = "D5 - - C5 A4 - | D5 - - E5 F5 - | E5 - - C5 A4 - | C5 - - - - . | Bb4 - - A4 G4 - | Bb4 - - C5 D5 - | C#5 - - A4 E4 - | A4 - - - - . | D5 - - C5 A4 - | D5 - - E5 F5 - | G5 - - F5 E5 - | F5 - - C5 A4 - | Bb4 - - D5 F5 - | E5 - - D5 Bb4 - | A4 - C5 - F5 - | E5 - G4 - Bb4 -";
        String shade = "Dm | Dm | Am | Am | Gm | Gm | A7 | A7 | Dm | Dm | C | F | Bb | C7 | F | C7";
        Roll r = new Roll(205, 6);
        r.clock(0, 60, 50, 2);
        r.arp(Voice.COMB, 0, 70, 65, "1 3 5 6 5 3", "F | F | Bb | C7").root(2, 60, "Bb | C7");
        r.line(Voice.PIPE, 4, 90, tune).pump(Voice.BASS, Voice.REED, 4, 84, 42, "r . c . c .", chords).arp(Voice.COMB, 12, 34, 65, ". 2 . 4 . 3", "F | Bb | Gm | C7 | F | Bb | C7 | F");
        // the wheel in deeper water
        r.line(Voice.REED, 20, 92, 0.96, 0, other).arp(Voice.COMB, 20, 52, 62, "1 2 3 4 3 2", shade).root(20, 74, shade).beat(Voice.DRUM, 20, 16, 46, 38, "x . . . . .");
        r.line(Voice.PIPE, 28, 58, 0.96, 0, "F4 - - - - - | F4 - - - A4 - | G4 - - - - - | A4 - - - F4 - | F4 - - - - - | G4 - - - - - | F4 - - - A4 - | G4 - - - E4 -");
        // drops that jump off its rim
        r.line(Voice.COMB, 36, 84, "F5 A5 C6 A5 F5 A5 | Bb5 D6 C6 A5 F5 C5 | G5 Bb5 A5 G5 F5 D5 | E5 G5 C5 E5 G5 Bb5 | A5 C6 F5 A5 C5 F5 | D5 F5 Bb5 F5 D5 Bb4 | C5 Bb4 A5 G5 E5 C5 | F5 - C5 - A4 - | A5 C6 F5 C6 A5 C6 | D6 F5 Bb5 D5 F5 Bb5 | G5 Bb5 D6 Bb5 G5 D5 | C6 G5 E5 Bb5 A5 G5 | F5 A5 C6 A5 F5 A5 | Bb5 D6 F5 D6 Bb5 F5 | C6 Bb5 G5 E5 C5 G5 | F5 - - - . .");
        r.line(Voice.PIPE, 36, 72, 0.97, 0, "A4 - - - - - | C5 - - - A4 - | Bb4 - - - - - | G4 - - - E4 - | A4 - - - - - | Bb4 - - - D5 - | G4 - - - Bb4 - | A4 - - - . . | C5 - - - A4 - | D5 - - - Bb4 - | Bb4 - - - G4 - | C5 - - Bb4 A4 G4 | A4 - - - C5 - | D5 - - - Bb4 - | G4 - E4 - C4 - | F4 - - - . .");
        r.pump(Voice.BASS, Voice.REED, 36, 86, 42, "r . c . c .", chords).beat(Voice.DRUM, 36, 16, 54, 38, "x . . . . .").beat(Voice.DRUM, 36, 16, 40, 64, ". . x . x .");
        // it slows down in the evening
        r.line(Voice.PIPE, 52, 84, 0.97, 0, "A4 - C5 - F5 - | - - - - C5 - | Bb4 - D5 - F5 - | - - - - D5 - | C5 - Bb4 - G4 - | F4 - - - - -").pump(Voice.BASS, Voice.REED, 52, 80, 38, "r . c . c .", "F | F | Bb | Bb | C7 | F");
        r.line(Voice.PIPE, 52, 50, 0.97, 0, "F4 - A4 - A4 - | - - - - A4 - | F4 - Bb4 - Bb4 - | - - - - F4 - | E4 - G4 - E4 - | C4 - - - - -");
        r.arp(Voice.COMB, 57, 62, 65, "1 2 3 4 5 6", "F | F").line(Voice.COMB, 59, 56, "F6 . . . . .").line(Voice.BASS, 58, 72, "F2 - - - - - | - - - . . .");
        return r.barrel(700);
    }

    /** Short and cheeky, in A minor, for somebody who has lost a screw and doesn't mind. */
    private static Barrel theLooseScrew() {
        String tune = "A4 . A4 C5 . A4 E5 . | D5 C5 . A4 . . E4 . | A4 . A4 C5 . E5 A5 . | G5 E5 . D5 E5 - . . | A4 . A4 C5 . A4 E5 . | F5 E5 . D5 . . C5 . | B4 . C5 D5 . B4 G#4 . | A4 . E5 . A4 . . .";
        String chords = "Am | Dm Am | Am | C E7 | Am | Dm | E7 | Am";
        String sunny = "E5 . G5 E5 . C5 . . | D5 . E5 D5 . B4 . . | C5 B4 C5 D5 E5 . C5 . | B4 . G4 . B4 . D5 . | E5 . G5 E5 . C5 . . | F5 . A5 F5 . D5 . . | E5 D5 C5 B4 C5 . D5 . | C5 . E5 . C5 . . .";
        String bright = "C | G7 | Am | G7 | C | F | C G7 | C", pump = "r . c . f . c .";
        Roll r = new Roll(152, 8);
        // wound up, click by click
        r.beat(Voice.TICK, 0, 1, 70, 50, "x . . . x . . .").beat(Voice.TICK, 1, 1, 76, 50, "x . x . x . x .").beat(Voice.TICK, 2, 1, 80, 74, "x x x x x x x x").line(Voice.BASS, 2, 78, "E2 . . . E2 . . . | E2 . E2 . E2 . G#2 .");
        r.line(Voice.PIPE, 3, 84, 0.8, 0, ". . E5 D#5 E5 F5 E5 .").clock(4, 32, 52, 2).clock(40, 12, 52, 2);
        r.line(Voice.PIPE, 4, 92, 0.75, 0, tune).pump(Voice.BASS, Voice.REED, 4, 84, 46, pump, chords).beat(Voice.DRUM, 4, 8, 60, 40, "x . . . o . . .");
        r.line(Voice.PIPE, 12, 80, 0.75, 0, tune).line(Voice.COMB, 12, 78, "A5 E5 A5 C6 . A5 E5 . | D5 F5 A5 E5 . C5 E5 . | A5 E5 A5 C6 . E5 A5 . | G5 E5 C5 D5 E5 G#5 B5 . | A5 E5 A5 C6 . A5 E5 . | F5 A5 D6 A5 . F5 D5 . | B4 D5 G#5 B5 . G#5 E5 . | A5 . E5 . A5 . . .");
        r.pump(Voice.BASS, Voice.REED, 12, 86, 42, pump, chords).beat(Voice.DRUM, 12, 8, 66, 40, "x . . . o . . .").beat(Voice.DRUM, 12, 8, 52, 64, ". . x . . . x o");
        r.line(Voice.REED, 20, 96, 0.8, 0, sunny).pump(Voice.BASS, Voice.COMB, 20, 84, 46, pump, bright).beat(Voice.DRUM, 20, 8, 60, 40, "x . . . o . . .");
        // the bass looks for it under the bench, the comb giggles
        r.line(Voice.BASS, 28, 100, 0.8, 0, "A2 - C3 - E3 - D3 C3 | A2 - . . . . . . | D3 - F3 - A3 - G3 F3 | E3 - . . . . . . | A2 - C3 - E3 - D3 C3 | A2 - . . . . . . | F3 - E3 - D#3 - E3 - | E2 - . . E2 - . .");
        r.line(Voice.REED, 28, 60, 0.8, 12, "A2 - C3 - E3 - D3 C3 | A2 - . . . . . . | D3 - F3 - A3 - G3 F3 | E3 - . . . . . . | A2 - C3 - E3 - D3 C3 | A2 - . . . . . . | F3 - E3 - D#3 - E3 - | E3 - . . E3 - . .");
        r.line(Voice.COMB, 28, 84, ". . . . . . . . | . . . . E5 F5 E5 . | . . . . . . . . | . . . . G#5 A5 G#5 . | . . . . . . . . | . . . . A5 B5 C6 . | . . . . . . . . | . . E5 . . . G#5 B5");
        r.line(Voice.PIPE, 36, 92, 0.75, 0, sunny).line(Voice.PIPE, 36, 56, 0.75, 0, "C5 . E5 C5 . G4 . . | B4 . C5 B4 . G4 . . | A4 G4 A4 B4 C5 . A4 . | G4 . D4 . G4 . B4 . | C5 . E5 C5 . G4 . . | C5 . F5 C5 . A4 . . | C5 B4 A4 G4 E4 . F4 . | E4 . G4 . E4 . . .");
        r.pump(Voice.BASS, Voice.REED, 36, 88, 44, pump, bright).beat(Voice.DRUM, 36, 8, 66, 40, "x . . . o . . .").beat(Voice.DRUM, 36, 8, 54, 64, ". . x . . . x o").line(Voice.COMB, 36, 50, ". . . . C6 . G5 . | . . . . B5 . G5 . | . . . . A5 . E5 . | . . . . G5 . B5 . | . . . . C6 . G5 . | . . . . A5 . F5 . | . . . . G5 . B5 . | . . . . C6 . . .");
        r.line(Voice.PIPE, 44, 96, 0.75, 0, tune).line(Voice.COMB, 44, 62, 0.9, 12, tune).pump(Voice.BASS, Voice.REED, 44, 90, 46, pump, chords).beat(Voice.DRUM, 44, 8, 70, 40, "x . . . o . . .").beat(Voice.DRUM, 44, 8, 56, 64, ". . x . . . x o");
        // there it is, it fell off
        r.line(Voice.PIPE, 52, 92, 0.75, 0, "A4 . A4 C5 . A4 E5 . | D5 C5 . A4 . . . .").pump(Voice.BASS, Voice.REED, 52, 86, 44, pump, "Am | Dm Am").line(Voice.COMB, 54, 80, "E6 . . C6 . A5 . E5 | . . C5 . . . A4 .").beat(Voice.TICK, 55, 1, 84, 76, ". . . . . x . x");
        r.line(Voice.PIPE, 56, 92, 0.7, 0, "E5 . G#4 . A4 . . .").line(Voice.PIPE, 56, 70, 0.7, 0, "B4 . E4 . E4 . . .").line(Voice.REED, 56, 60, 0.7, 0, "E4+G#4 . D4+E4 . C4+E4 . . .").line(Voice.BASS, 56, 90, 0.8, 0, "E2 . E2 . A2 . . .").beat(Voice.DRUM, 56, 1, 72, 40, "x . x . x . . .");
        return r.barrel(1100);
    }

    /** Slow, in E flat, for the end of the day. */
    private static Barrel lastLampLit() {
        String tune = "Eb4 - G4 Ab4 Bb4 - Eb5 - | C5 - Bb4 G4 Ab4 - Eb4 - | F4 - Ab4 Bb4 C5 - Ab4 - | Bb4 - - - - - . . | Eb4 - G4 Ab4 Bb4 - Eb5 - | F5 - Eb5 C5 Eb5 - Bb4 - | C5 - Ab4 F4 G4 - F4 - | Eb4 - - - - - . .";
        String chords = "Eb | Ab | Fm | Bb7 | Eb Cm | Ab Eb | Fm Bb7 | Eb";
        String other = "G4 - C5 - Eb5 - D5 C5 | Bb4 - G4 - Bb4 - - - | Ab4 - C5 - F5 - Eb5 C5 | D5 - - - Bb4 - - - | G4 - C5 - Eb5 - F5 G5 | F5 - Eb5 - C5 - Ab4 - | Bb4 - G4 - Ab4 - F4 - | G4 - - - F4 - - -";
        String window = "Cm | Gm | Fm | Bb7 | Cm | Ab | Eb Bb7 | Eb Bb7";
        Roll r = new Roll(292, 8);
        r.clock(0, 33, 34, 2);
        r.arp(Voice.COMB, 0, 58, 63, "1 2 3 4 5 4 3 2", "Eb | Ab | Eb | Bb7").root(2, 50, "Eb | Bb7");
        // a music box on the window sill
        r.line(Voice.COMB, 4, 92, 0.95, 12, tune).pad(Voice.PIPE, 4, 26, 55, chords).root(4, 60, chords);
        r.line(Voice.PIPE, 12, 82, 0.97, 0, tune).arp(Voice.COMB, 12, 44, 63, "1 2 3 4 5 4 3 2", chords).root(12, 72, chords);
        r.line(Voice.REED, 12, 34, 0.98, 0, "G3 - - - Bb3 - - - | C4 - - - Ab3 - - - | Ab3 - - - C4 - - - | D4 - - - Bb3 - - - | Bb3 - - - C4 - - - | C4 - - - Bb3 - - - | Ab3 - - - Bb3 - - - | G3 - - - - - . .");
        // someone goes round and looks after the fires
        r.line(Voice.REED, 20, 72, 0.98, 0, other).pump(Voice.BASS, Voice.COMB, 20, 72, 40, "r . c . f . c .", window).line(Voice.PIPE, 24, 46, 0.98, 0, "Eb4 - - - G4 - - - | C4 - - - Eb4 - - - | G4 - Eb4 - F4 - D4 - | Eb4 - - - D4 - - -");
        r.line(Voice.COMB, 20, 40, ". . . . . . G5 . | . . . . . . D5 . | . . . . . . C6 . | . . . . F5 . D5 . | . . . . . . G5 . | . . . . . . Eb5 . | . . . . . . . . | . . Bb5 . . . D6 .");
        r.line(Voice.PIPE, 28, 80, 0.97, 0, "Eb4 - G4 Ab4 Bb4 - Eb5 - | F5 - Eb5 C5 Eb5 - Bb4 - | C5 - Ab4 F4 G4 - F4 - | Eb4 - - - - - - - | - - - - . . . .").line(Voice.PIPE, 28, 44, 0.97, 0, "Bb3 - Eb4 F4 G4 - G4 - | Ab4 - Ab4 Ab4 G4 - G4 - | Ab4 - F4 C4 D4 - D4 - | Bb3 - - - - - - - | - - - - . . . .");
        r.arp(Voice.COMB, 28, 46, 63, "1 2 3 4 5 4 3 2", "Eb Cm | Ab Eb | Fm Bb7 | Eb").root(28, 74, "Eb Cm | Ab Eb | Fm Bb7 | Eb | Eb").line(Voice.COMB, 32, 60, "Eb5 . G5 . Bb5 . Eb6 .");
        return r.barrel(1500);
    }
}
