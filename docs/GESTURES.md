# Gesture mapping

MediaPipe hand landmarks are normalized to the image. Index fingertip (landmark 8) moves the pointer. Thumb-index pinch (normalized distance below 0.28 palm scale) maps to left click; thumb-middle maps to right click. Vertical index motion above a 0.04 normalized deadband maps to scroll. These initial thresholds need recorded fixtures, debounce/state transitions and real-device tuning before use.
