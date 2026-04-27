# Design System Specification: The High-End Event Experience

## 1. Overview & Creative North Star
The Creative North Star for this design system is **"The Ethereal Concierge."**

We are moving away from the "utilitarian grid" common in event apps and toward a high-end editorial experience. This design system treats every event as a premium invitation. By leveraging Material Design 3 logic but stripping away its rigid, boxy constraints, we create a layout that feels organic, airy, and expensive.

We break the "template" look through **intentional asymmetry**—such as oversized display typography paired with generous whitespace—and **tonal layering**, where depth is communicated through soft shifts in color rather than harsh lines.

---

## 2. Colors & Surface Logic
The palette is anchored by a high-energy Electric Blue (`primary: #183ce6`), balanced against a sophisticated suite of "Cool Grays" and "Clean Whites."

### The "No-Line" Rule
To maintain a premium feel, **1px solid borders are strictly prohibited** for sectioning or containment. Boundaries must be defined through:
*   **Background Shifts:** Placing a `surface_container_low` card on a `surface` background.
*   **Tonal Transitions:** Using subtle shifts between `surface_container` tiers to indicate grouping.

### Surface Hierarchy & Nesting
Treat the UI as a series of physical layers, like stacked sheets of frosted glass.
*   **Base:** `surface` (#f8f9fc) is your primary canvas.
*   **Cards:** Use `surface_container_lowest` (#ffffff) for primary content cards to create a "lifted" look.
*   **Sections:** Use `surface_container` (#edeef1) for grouping secondary information.

### The "Glass & Gradient" Rule
Floating elements (like bottom navigation or ticket overlays) should utilize **Glassmorphism**. Apply `surface` colors at 80% opacity with a `20px` backdrop-blur.
*   **Signature Gradients:** For primary CTAs, use a linear gradient from `primary` (#183ce6) to `primary_container` (#3d5afe) at a 135° angle. This adds "soul" and dimension to an otherwise flat interface.

---

## 3. Typography
We utilize a dual-typeface strategy to balance editorial flair with high-performance legibility.

*   **The Personality (Manrope):** Used for `display` and `headline` roles. Manrope’s wide apertures and modern geometric construction feel authoritative yet welcoming. Use `display-lg` (3.5rem) for hero event titles to create an "Editorial" impact.
*   **The Logic (Inter):** Used for `title`, `body`, and `label` roles. Inter provides maximum legibility for ticketing details, dates, and terms.

**Hierarchy Strategy:**
Always pair a `display-sm` headline with `body-md` text. The drastic jump in scale is a hallmark of premium design, guiding the user's eye to the most critical information first.

---

## 4. Elevation & Depth
In this design system, depth is a feeling, not a shadow effect.

### The Layering Principle
Achieve hierarchy by "stacking" container tiers. For example:
1.  **Level 0:** `surface` (The App Background)
2.  **Level 1:** `surface_container_low` (A Content Section)
3.  **Level 2:** `surface_container_lowest` (An Interactive Card)

### Ambient Shadows
Shadows should only be used on "Floating" elements (like a FAB or a floating ticket).
*   **Values:** Blur: `24px`, Y-Offset: `8px`, Spread: `0`.
*   **Color:** Use the `on_surface` color at **6% opacity**. Never use pure black or dark gray; the shadow must feel like a natural light obstruction on a cool-toned surface.

### The "Ghost Border" Fallback
If a border is required for accessibility (e.g., in a high-contrast mode), use a **Ghost Border**: the `outline_variant` token at **15% opacity**. 100% opaque borders are considered a design failure within this system.

---

## 5. Components

### Buttons
*   **Primary:** High-gloss. Uses the `primary` to `primary_container` gradient. Border radius: `xl` (3rem) for a pill-shaped, modern feel.
*   **Secondary:** Ghost style. No background fill; use `primary` for text and a "Ghost Border."
*   **Padding:** Vertical `16px`, Horizontal `32px`. Buttons must feel "chunky" and tactile.

### Cards & Event Lists
*   **Structure:** No divider lines. Separate list items using `16px` of vertical whitespace.
*   **Radius:** Always use `lg` (2rem) or `xl` (3rem) for cards.
*   **Visual Interest:** Use `primary_fixed_dim` for small metadata tags (e.g., "Sold Out" or "VIP") to provide a soft color pop without overwhelming the image.

### Input Fields
*   **Style:** Minimalist. `surface_container_highest` background with a `md` (1.5rem) corner radius.
*   **Focus State:** Transition the background to `surface_container_lowest` and add a 2px `primary` "Ghost Border" at 40% opacity.

### The Ticket Stub (Custom Component)
*   **Style:** Use `surface_container_lowest` with a `xl` radius.
*   **Interactivity:** Use a subtle `tertiary_container` (vibrant orange/red) accent only for the "Entry QR Code" section to ensure it is the focal point during entry.

---

## 6. Do's and Don'ts

### Do:
*   **Do** use extreme whitespace. If you think there is enough space, add 8px more.
*   **Do** use `display-lg` typography that purposefully bleeds near the edges of the screen for a "Magazine" feel.
*   **Do** use `9999px` (full) roundedness for selection chips and tags.

### Don't:
*   **Don't** use 1px dividers between list items. Use tonal shifts or space.
*   **Don't** use pure black (#000000). Use `on_surface` (#191c1e) for all "black" text to maintain the cool, premium tint.
*   **Don't** use small corner radii. Anything less than `sm` (0.5rem) will break the soft, modern aesthetic of the system.
*   **Don't** clutter the screen. If a piece of information isn't vital for the current user's step, hide it in a "More Info" progressive disclosure.