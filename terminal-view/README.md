# DroidPy-patched Termux TerminalView

This module vendors the `terminal-view` source from
https://github.com/termux/termux-app/tree/v0.118.0/terminal-view.

The upstream project identifies the `terminal-view` library as an Apache
License 2.0 exception (see the upstream `LICENSE.md`). The license text is
retained in `LICENSE-APACHE-2.0.txt`.

DroidPy's changes are intentionally limited to:
- Preserve the native scrollback viewport while new PTY output arrives;
  keep following output only when the user is already at the bottom.
- Keep normal terminal fling velocity aligned with the finger direction;
  upward swipes move toward older rows and downward swipes return to live output.
- Cancel a previous fling when a new touch gesture begins, so fast repeated
  swipes are not discarded while an earlier Scroller animation is still active.
- Keep the mouse-tracking wheel direction mapping unchanged.
- Use a 0.5 fling velocity multiplier for deliberate fast swipes.

All other upstream terminal rendering, keyboard input, mouse handling,
selection, and clipboard behavior is retained from v0.118.0.


### Follow-up drag direction correction
- Android GestureDetector reports upward finger travel as positive distanceY,
  while TerminalView.doScroll expects negative rows to move into scrollback.
  Convert finger distance to the terminal's row coordinate before applying
  the pixel-to-row remainder, and cover both directions plus sub-row accumulation
  with unit tests.
