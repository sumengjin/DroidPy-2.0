# DroidPy-patched Termux TerminalView

This module vendors the `terminal-view` source from
https://github.com/termux/termux-app/tree/v0.118.0/terminal-view.

The upstream project identifies the `terminal-view` library as an Apache
License 2.0 exception (see the upstream `LICENSE.md`). The license text is
retained in `LICENSE-APACHE-2.0.txt`.

DroidPy's changes are intentionally limited to:
- Preserve the native scrollback viewport while new PTY output arrives;
  keep following output only when the user is already at the bottom.
- Increase the native fling velocity multiplier from 0.25 to 0.5 so a
  deliberate fast swipe can traverse scrollback more naturally.

All other upstream terminal rendering, keyboard input, mouse handling,
selection, and clipboard behavior is retained from v0.118.0.
