"""Local injection kill switch state."""
class KillSwitch:
    def __init__(self):
        self.enabled = True

    def update(self, ctrl, alt, esc):
        self.enabled = not (ctrl and alt and esc)
        return self.enabled
