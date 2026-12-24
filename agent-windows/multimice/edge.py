"""Right-edge handoff state machine."""
class EdgeHandoff:
    LAPTOP, PHONE = "laptop", "phone"

    def __init__(self, width, threshold=1):
        self.width, self.threshold, self.owner = width, threshold, self.LAPTOP

    def update(self, x, phone_connected=False):
        at_edge = x >= self.width - self.threshold
        if self.owner == self.LAPTOP and at_edge and phone_connected:
            self.owner = self.PHONE
        elif self.owner == self.PHONE and (not phone_connected or x < self.width - self.threshold):
            self.owner = self.LAPTOP
        return self.owner