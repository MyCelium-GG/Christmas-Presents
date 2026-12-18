# Changelog

## [1.3.4] - 2026-12-18

### Changed
- NeoForge and Forge: also for Minecraft 26.4.1.
- Requires Mycel 1.9.2 or newer.

### Fixed
- Forge 26.4: no more crash at startup on Forge 26.4-67.0.6 and newer, which includes Forge for 26.4.1 (Forge removed the call the mod used to add its settings screen).

## [1.3.3] - 2026-12-17

### Changed
- Fabric: also for Minecraft 26.4.1 (the 26.4 jar runs on it unchanged).
- Requires Mycel 1.9.1 or newer.

## [1.3.2] - 2026-12-11

### Added
- Forge support on Minecraft 26.4.

### Changed
- Requires Mycel 1.8.2 or newer.

## [1.3.1] - 2026-12-09

### Added
- NeoForge support on Minecraft 26.4.

### Changed
- Requires Mycel 1.8.1 or newer.

## [1.3.0] - 2026-12-08

### Added
- Minecraft 26.4 support on Fabric. Forge and NeoForge follow as soon as they support 26.4.

### Changed
- Requires Mycel 1.8.0 or newer.

### Fixed
- A present's look, label and Wrap button can only be changed through that present's own wrapping menu. Before, a modified client with any hopper open nearby could change or wrap someone else's unfinished present.

## [1.2.0] - Unreleased

### Added
- Naughty presents: a new button in the wrapping menu turns a present into a prank. Nobody knows until it opens, nobody gets hurt and the gifts inside still come out.
  - Coal: a lump of "Coal from the Naughty List", signed by you, pops out with the gifts in a puff of smoke.
  - Snowball: a burst of snow in the opener's face, and the frost creeps over their screen for a moment.
  - Jack-in-the-box: your own head springs out on a spring, bounces and laughs, and the opener jumps back.
- `naughtyPresents` setting for servers (on by default). Off: naughty presents open like normal ones.

### Changed
- The wrapping menu is a little taller to fit the new button.

## [1.1.0] - 2026-11-26

### Added
- Do not open until: pick when a present may be opened in the wrapping menu (Any time, Christmas Eve, Christmas Day or New Year). Until that day it stays shut, even for the player it is for, and trying early makes it wobble and tells you how many days are left. The day is written on the name tag and in the tooltip.

## [1.0.0] - 2026-11-21

### Added
- The Present: put up to five gifts inside and design it in the wrapping menu: paper colour and pattern (plain, stripes, dots, stars), ribbon colour, box shape (cube, tall, wide, small) and bow (bow, big bow, rosette, knot), with a live preview and a Surprise me button.
- Write who it is for: a name tag hangs on the front, and only that player can open it.
- Opening: you step up to the present and unwrap it with both hands. The bow comes undone, the lid flies off, the sides fold open and the gifts rise out, then drop as items. Other players see you reach in.
- Not your present? You get bumped back, the present wobbles and says whose it is.
- A present keeps its gifts, look and name when you break it, and whoever wrapped it can sneak + right-click to unwrap it again.
- Settings: only open presents from December 24 to 26, or let anyone open any present.
- In 11 languages.
