# Rem Live Wallpaper 1.2.1

## Final release candidate

This build keeps the 1.2.0 visual and activity improvements and fixes release signing so subsequent APKs can install as updates.

### Final polish included
- Tea cup is grounded on the desk's free right-hand surface and moves smoothly to Rem's hand for a sip.
- Rem blinks naturally in the visible window-sitting pose; blinking is skipped when a motion-atlas pose would not match the eye coordinates.
- A direct tap on Rem now produces only her greeting reaction, never an overlapping furniture command.
- Plant-checking pause is closer to the shelf plant.
- Launch screen includes the control guide.
- Existing pixel-art atlas remains the source of truth; hair strand highlights, fabric folds, palette refinement and near-transparent artifact cleanup are preserved.
- Desk chair transitions are in-place between desk scenes and use a left-side aisle when leaving.
- Rain remains behind the window glass; localized lightning no longer flashes a rectangular pane.

### Controls
- Tap Rem: heart reaction.
- Bed tap: music or handheld game. Bed long-press: sleep.
- Window tap: smoke break. Window long-press: watch the rain.
- Coffee table tap: tea. Coffee table long-press: sketchbook.
- Plant tap: plant-checking pause.
- Desk/chair tap: return to desk gaming.

### Version and signing
- Version code 4, version name 1.2.1.
- The CI build now creates an explicit JKS debug keystore, uses it for signing, and successfully saves it to the persistent cache for reuse by subsequent builds.
- The previous CI releases used different auto-generated debug keys, so a one-time uninstall may be required to move to this stable signing identity. Future builds should retain the same signing certificate and install over this release.
