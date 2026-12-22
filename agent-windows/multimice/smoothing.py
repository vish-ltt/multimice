"""One Euro filter, independently implemented from Casiez et al. (2012)."""
import math


class OneEuro:
    def __init__(self, min_cutoff=1.0, beta=0.02, derivative_cutoff=1.0):
        self.min_cutoff, self.beta, self.derivative_cutoff = min_cutoff, beta, derivative_cutoff
        self.x = self.dx = self.t = None

    @staticmethod
    def _alpha(cutoff, dt):
        tau = 1.0 / (2.0 * math.pi * cutoff)
        return 1.0 / (1.0 + tau / dt)

    def reset(self):
        self.x = self.dx = self.t = None

    def filter(self, value, timestamp):
        if self.t is None:
            self.x, self.dx, self.t = value, 0.0, timestamp
            return value
        dt = timestamp - self.t
        if dt <= 0:
            raise ValueError("timestamps must increase")
        d = (value - self.x) / dt
        a_d = self._alpha(self.derivative_cutoff, dt)
        self.dx += a_d * (d - self.dx)
        cutoff = self.min_cutoff + self.beta * abs(self.dx)
        self.x += self._alpha(cutoff, dt) * (value - self.x)
        self.t = timestamp
        return self.x
