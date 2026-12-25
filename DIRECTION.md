# Direction — أطوار (Atwar)

## Who and where
Libyan mothers (and fathers), Arabic only, on mid-range Android phones, often one-handed, often at night while feeding,
sometimes with a grandmother reading over the shoulder. Large type, high contrast, nothing that needs explaining.

## The notebook (owner's choice, 2026-12-23)
A mother's paper notebook on ruled paper, in which the moon is drawn in pencil and coloured pens. Calm first: one page,
one drawing, a few written lines. The moon is the app's name (أطوار), so it carries the design rather than decorating it.
Reference: the owner's canvas, design J. Every page is drawn this way since 2026-12-24.

### What can be tapped
**A pen line around it = it can be tapped. No line = for reading.** The first pages had no borders and misled people
(owner, 2026-12-24), so this rule has no exceptions.
- A frame has no fill: the paper and its ruled lines show through it (owner, 2026-12-24). Its words stand on those lines,
  and its small moon stands in the margin. Only the main button of a page is coloured in, and a chosen answer is tinted.
- The end of a frame says what a tap does: an arrow opens a page, a caret unfolds what is under it, or a word (تسجيل).
- An answer has a moon: full = chosen. A dashed line = not possible now. An empty circle only where it can be ticked.
- Frames without a mark start beside the red margin line, so it never runs through words.
- Sections have a handwritten title with a highlighter stroke, so the eye finds the parts of a long page.

### Paper (`components/Paper.kt`)
- The page is bound on the **right** (Arabic): shade at the spine, edges of the pages under it on the left, cover behind.
- Ruled lines every `LINE` (34 sp) with the red margin line on the right. **Everything written takes a whole number of
  lines** (`NotebookType` styles through `grown()`; `BlankLine` for space), so writing sits on the lines at any text size.
- Marks go in the margin (`MarginEntry`), words beside it (`Written`). Details open under an entry at a tap. Skipped = an
  empty ring with a pencil stroke through it.
- A question is a slip of the same paper laid over the page (`PaperSlip`); the calendar wears the page's paper and pencil
  (`PaperCalendar`).
- Five paper tabs hang from the foot of the page; the open one is longer and of the page's own paper. Pages without a
  tab are in the index (الفهرس). At the top of every page: the profile's name, and "الطوارئ" in red.

### Moons (`components/PencilMoon.kt`)
- `DrawnMoon` (one per page, large) and `SmallMoon` (margin, tabs, rows): real pencil texture, cut to the phase.
- **Tonight's moon is the real one** (`logic/MoonSky`), leaning as it does over Libya, its dark side shaded in graphite
  by day. The nine moons of a pregnancy stand upright (`MoonSky.phaseFor`). Any other moon is only a mark: empty, lightly coloured, or full.
- One pencil per subject: rose = vaccines (blue for the father), gold = skills, teal = growth, violet = the mother's own
  pages. One pencil for each moon (owner, 2026-12-24). An empty ring = a moon still to come.
- **One moon is one real month of 29 or 30 days** (owner, 2026-12-25). A longer wait is a row of moons, never one moon filled more slowly:
  nine for a pregnancy, forty nights for الأربعين, about five until a vaccine 147 days away. Within a month, the wait ends "when the moon looks like this".
- **Things done are a pencil bar, never a moon** (owner, 2026-12-25; `components/PencilBar.kt`): a thin pencil frame across the page, coloured in
  from the right in the subject's pencil, its number written over it. The frame is graphite, not the pen's blue: it cannot be tapped.

### Ink (`theme/Notebook.kt` is the source of truth; day / night, mother / father)
Paper #FAF9F5 / #262D38 · print #2C2D31 / #E2DED4 · pen #2A3D70 / #F1E7CF · red pen #B3262E / #F0A09B, only for
emergencies and late doses. A pencil's `text` colour is for words, its `stroke` only for drawing.

### Type
**Aref Ruqaa** (handwriting: the heading, the name, section titles, notes) and **Noto Naskh Arabic** (printed text, verses). Both
OFL, in `res/font`, licences in `assets/licenses`. Aref Ruqaa has no ﷺ or Qur'anic pause marks: print those in Naskh.

### Motion
- Changing tab turns the page about the spine (620 ms). On the page, only lines opened by a tap unfold, and a small moon
  fills when something is recorded.
- A pencil colours the large moon, or the bar, the first time a page is opened and when it changes; then it is put away.
- Nothing loops, except an exercise's two pose pictures taking turns (owner, 2026-10-16). With the phone's animations off, everything is simply there.

### Outside the app
- The slip on the home screen is a torn piece of the same page: ruled, with its margin line and one moon. The writing grows with the slip,
  and a sentence is wrapped rather than cut.
- Things drawn at their true size (weeks 4–12) stand beside a pencil ruler, so the size can be believed.
- What was found by the search is marked with the same highlighter as the titles; an answered question is struck through with a pen.

### Banned on ruled paper
Filled cards, frames around reading text, emoji or icons as decoration, letter-spacing, progress rings, washi tape/stickers/clips or other scrapbook clutter, writing that floats
between lines, a second large drawing on a page, red for anything but emergencies and late doses.
