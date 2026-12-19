package lean.on;

/**
 * Tells real typing apart from arms, elbows or palms leaning on the keyboard.
 * Keys arrive in bursts (split by pauses). A burst is thrown away if it looks like leaning:
 * 3+ keys held at once, a key held down long enough to auto-repeat, 3+ keys landing within
 * a few ms of each other, the same key 4+ times in a row, or letters with almost no vowels.
 * Pure Java, memory only: nothing is ever written to disk.
 */
final class Typing {
    static final int MAX = 500;            // max characters kept
    private static final long PAUSE = 700; // ms of silence that ends a burst
    private static final long MASH = 30;   // ms between key presses that counts as "at once"

    private final StringBuilder buf = new StringBuilder(), burst = new StringBuilder();
    private int down, mash;
    private boolean junk;
    private long last = Long.MIN_VALUE / 2;

    /** A non-modifier key went down. ch = its character (0 if none). */
    void down(long t, int repeat, boolean delete, int ch) {
        if (t - last > PAUSE) end();
        mash = t - last < MASH ? mash + 1 : 0;
        last = t;
        if (repeat > 0) { junk = true; return; }
        if (++down >= 3 || mash >= 2) junk = true;
        if (delete) {
            if (burst.length() > 0) burst.setLength(burst.length() - 1);
            else if (buf.length() > 0) buf.setLength(buf.length() - 1);
        } else if (ch >= ' ') {
            burst.append((char) ch);
        }
    }

    /** A non-modifier key went up. */
    void up() { if (down > 0) down--; }

    /** Closes the current burst, keeping it only if it looks like real typing. */
    void end() {
        if (!junk && real(burst) && buf.length() + burst.length() <= MAX) buf.append(burst);
        burst.setLength(0);
        junk = false;
        mash = 0;
    }

    String peek() { end(); return buf.toString(); }

    void clear() { buf.setLength(0); burst.setLength(0); junk = false; mash = 0; }

    static boolean real(CharSequence s) {
        int letters = 0, vowels = 0, run = 1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (i > 0 && c == s.charAt(i - 1) && c != ' ') { if (++run >= 4) return false; } else run = 1;
            if (c < 128 && Character.isLetter(c)) {
                letters++;
                if ("aeiouyAEIOUY".indexOf(c) >= 0) vowels++;
            }
        }
        return letters < 4 || vowels * 100 >= letters * 15;
    }
}
