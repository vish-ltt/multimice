"""Gesture interpretation for normalized MediaPipe hand landmarks."""
import math


def distance(a, b):
    return math.dist(a, b)


def classify(hand, previous_index_y=None, scroll_deadband=0.04):
    """Input is a 21-item normalized (x,y) list. Returns semantic events."""
    if len(hand) != 21:
        return []
    thumb, index, middle = hand[4], hand[8], hand[12]
    scale = max(distance(hand[0], hand[9]), 1e-6)
    events = []
    if distance(thumb, index) / scale < 0.28:
        events.append(("button", 0))
    elif distance(thumb, middle) / scale < 0.28:
        events.append(("button", 1))
    if previous_index_y is not None and abs(index[1] - previous_index_y) >= scroll_deadband:
        events.append(("scroll", -1 if index[1] < previous_index_y else 1))
    events.append(("move", index))
    return events
