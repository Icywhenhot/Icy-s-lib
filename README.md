# Icy's Lib

Shared code for my mods. Each mod ships its own guidebook art and a `book.json`, and the lib draws it.
The lib also loads and renders animated geometry for entities and equipment.

## Using it

```groovy
repositories {
    mavenLocal {
        content { includeGroup 'icy.lib' }
    }
}

dependencies {
    implementation "icy.lib:icys_lib-fabric-${minecraft_version}:${icys_lib_version}"
}
```

and in `fabric.mod.json`:

```json
"depends": {
  "icys_lib": ">=1.0.0"
}
```

Run `gradlew publishToMavenLocal` here first.

## Books

A book `mymod:guide` lives at `assets/mymod/icys_lib/books/guide/`:

- `book.json`: canvas size, texture folder, text style and the layer list
- `entries/<category>/<name>.json`: content the `list`, `choice` and `items` layers read

Layers are drawn in order. Art can be full-canvas PNGs with only the piece opaque; the lib finds each
piece's bounds and click mask from its alpha, so most layers need no coordinates.

Layer types: `image`, `button`, `choice`, `list`, `text`, `items`. Any layer takes `when`
(`{"tab": "structures"}`, a list of values, or `""` for unset) and `unless`, the same shape, which
hides the layer when any listed key matches. Texture and text strings take
`${key}` from the book's state, with a `fallback`.

A `choice` takes its options from an `options` map, or from entries: give it a `category`, an optional
`where` and an `option` sprite like `"mob_${mob}_selected"`, filled in with each entry's name.

A `text` with `"on": <sprite>` places its `area` relative to that sprite's bounds and is skipped when the
sprite is missing, so a label can follow art that moves with the state.

`book.json` can take a `bend`: `top` is a list of `[x, drop]` points tracing how far the page's top edge
dips below flat, and `fade` is the `[y, y]` range over which that dip eases to nothing. Text (letter by
letter) and items then follow the page curve. Give a `text` or `items` layer `"bend": false` to keep it
straight, e.g. text that sits on a piece of art.

A `list` lays its entries out along `step`; give it `columns` to wrap them into a grid and `scale` to
draw its frames and icons smaller or larger. Give a grid `rows` and only that many rows show, with the
mouse wheel moving through the rest a row at a time. A `text` with a `scrollbar` scrolls too, a couple of
lines per notch, instead of cutting off what doesn't fit. Either takes
`"scrollbar": {"area": [x, y, w, h], "track": "#RRGGBB", "thumb": "#RRGGBB"}`, drawn only when there's
more to see. A `text` can also take `"notch": [left, right, lines]` to pull its first `lines` lines in
from the left and right by that much, so a paragraph can start beside a picture and widen underneath it.
An `items` layer draws the item ids in an entry's `field`; an id can also be
`{"item": "minecraft:wheat", "name": "lang.key"}` to show that name in its tooltip instead of the item's own.
An `entity` layer draws a live mob inside `area`: `entity` is its type id (templates work), `yaw`, `tilt` and
`fill` set the starting angle and how much of the box it fills, `lower` sinks it that many book pixels, and dragging across it turns it. Give it a
`preview` id and register `IcyBooks.preview(id, preview)`: `style` runs every frame and `tick` twenty times a
second, both with the book's state, so a mod can dress the mob from it (and write values back for text to show).
A `button` can skip `action` and change state instead: `"set": {"key": "value"}`, or `"add": {"key": 1}` to step
a number. Any `image` or `button` can take `"selected": {"key": "value"}` and a `lift`, held while the state
matches; hover is ignored while it does.
A `list` can take `"page": {"key": "page", "size": 8, "from": 0, "count": 4}` to show `count` entries starting
`from` into page number `key` (pages of `size`), so two lists can split one page across both sides of the book.
It keeps the page in range and sets `<key>_prev` and `<key>_next` to `yes` when there's a page that way, for arrow
buttons to show on; the mouse wheel over it turns pages too. `"marks"` draws small sprites on every entry:
`{"sprite": ..., "slot": [x, y], "key": "done.${name}", "tip": "lang.key"}` draws at `slot` while that state is set
(always, without a `key`) and shows `tip` as a tooltip there. `"go": {"tab": "${group}", "breed": "${name}"}` makes
clicking an entry set those keys instead, filled from the entry's own fields, to jump to its page.
A mod can feed state in with `IcyBooks.state(bookId, state -> ...)`, run every frame the book is open.
A `choice` option can take `"icon": {"item": "minecraft:egg", "at": [x, y], "size": 10}`, drawn on the option and
moving with it.
An `image` with a `label` can take `"fit": {"pad": 6, "edge": 4}` to shrink to its text: the first and last
`edge` columns stay as drawn, the middle column repeats to fit the label plus `pad` on each side, and it
never grows past the art's own width.
Anywhere a texture can be an object (`{"texture": ..., "region": ..., "at": ...}`) it can also take `scale`
to draw that piece larger or smaller from `at`; it snaps to whole screen pixels so pixel art stays crisp,
centred on the size it asked for.
A `recipe` layer
draws an entry's `recipe` field (nine slots, each an item id, a list of ids to cycle through, or `""`) into
a 3x3 grid at `at` with `cell` spacing, puts the entry's icon item at `result`, and draws its `art` only
when the entry has a recipe. Give it a `key` and it sets that state to `yes` or `""`, so other layers can
lay out differently for entries without one.

Items are drawn at the largest size up to their `size` whose pixels land on whole screen pixels, centered
in their box, so they stay sharp at every scale.

An entry's `icon` is an `item` (a list of ids cycles, in step with recipe slots) or a `texture` drawn at
item size.

Any `image`, `button`, `choice` or `list` layer can take `"hover": [dx, dy]`, which slides it while the
mouse is over it, and `"press": [dx, dy]`, a short bump when it is clicked. Only the topmost thing under
the mouse counts as hovered, so art drawn over a piece covers it.

A `choice` option can be an object instead of a texture name:
`{"texture": "tab_items", "highlight": "tab_items_glow", "lift": [3, 0], "hover": [2, 0]}`. `lift` is
where the selected option slides to, `highlight` is drawn on top while it is selected or hovered, and
`lift`, `hover` and `press` on the option override the layer's own. Entry-driven choices take a
`highlight` pattern next to `option`.

`choice` and `list` take `"clears": ["key", ...]`: picking an option sets those keys to `""`. Clicking a
choice's already selected option clears them too, so a tab clicked again goes back to its first page.
Give a `list` `"empty": true` and it starts with nothing picked instead of its first entry. A `list` can also write a
`caption` under every entry: `"caption": {"text": "breed.mymod.${name}", "area": [-9, 18, 34, 10]}`, with
`${name}` the entry's name and `area` relative to the entry's frame. A `fallback` key is used when `text` has no translation, and `scale` sets its own text size. It wraps and centers inside the area
and moves with the entry when it is hovered.

Give a `choice` `"peek": "key"` and that key holds the last option the mouse was over (`""` until the
first one), so other layers can preview it.

A `bar` layer draws its texture cut off at a fraction of its width: `{"type": "bar", "texture":
"speed_fill", "category": "classes", "entry": "${peek}", "field": "max_speed", "top": 15}` fills
`max_speed / top` of the bar, and slides to the new value when the entry changes. A missing entry or
field empties it. It also fills up from empty every time it comes back on screen.

`"text": {"wear": ["#3A2714", "#4A3320", ...]}` gives every letter of default-coloured text one of those
inks, picked per letter and fixed, so it reads like worn handwriting. Text with its own `color` is left
alone.

An `image` or `button` can carry a `label`: `"label": {"text": "mymod.guide.topic", "area": [17, 2, 64, 11]}`,
with `area` relative to the image's own bounds. The label is drawn straight (no page bend), centered unless
`align` says otherwise, and moves with the image when it is hovered or pressed.

A `button`'s `action` is `close`, or any id a mod registered with `IcyBooks.action(id, runnable)`, run on
click. That is how a book opens a mod's own screen.

`book.json` takes a `zoom`, default `1`: `1.1` draws the whole book 10% bigger. Anything other than a
whole number scales the pixel art by an uneven amount, so some pixels come out a screen pixel wider than
their neighbours.

A mod can let players pick the size: `IcyBooks.zoom(id, supplier)` replaces the book's own `zoom`, and a
size too big for the window stops at the biggest one that fits.

In game: `/icys_lib book <id>` opens a book, `/icys_lib debug` outlines click areas and shows canvas
coordinates.
