"""Right-edge handoff state machine."""
class EdgeHandoff:
    LAPTOP, PHONE = "laptop", "phone"

    def __init__(self, width, threshold=1):
        self.width, self.threshold, self.owner = width, threshold, self.LAPTOP

    def update(self, x):
        if self.owner == self.LAPTOP and x >= self.width - self.threshold:
            self.owner = self.PHONE
        elif self.owner == self.PHONE and x < self.width - self.threshold:
            self.owner = self.LAPTOP
        return self.owner
