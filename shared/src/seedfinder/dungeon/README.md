# Independent dungeon RNG lattice reversal

Scope: reverse a sequence of observed Java Random high-bit outputs to candidate
48-bit *internal* RNG states immediately before the first draw. The code in
this directory is independently authored and offered under the adjacent
public-domain dedication in the repository LICENSE. External runtime dependencies retain their own terms.

## Mathematical derivation

Let M = 2^48, a = 25214903917, c = 11. The state transition is
s[t+1] = (a*s[t] + c) mod M. For a power-of-two bound 2^b, nextInt
returns the top b bits of the next state. If the observed output is v,
the next state lies in [v*2^(48-b), (v+1)*2^(48-b)-1]. A known plain
floor block can constrain nextInt(4) to 0; a mossy one constrains the
output to the range 1 through 3.

Choose exact observations. Express every selected state as an affine
function of the first selected state, modulo M. Weight each coordinate
by 2^b, so every observation interval has the same scaled width M.
One basis row contains the weighted affine coefficients; the other rows
add independent multiples of the weighted modulus. Consequently every
consistent state vector lies at some integer lattice point in the translated
observation box. Conversely a lattice point in that box determines the first
selected state and hence the original internal RNG state.

Integer size reductions and adjacent basis swaps improve the geometry while
preserving the lattice exactly. They are guided by approximate projections.
The final Gram matrix is factored with exact rational arithmetic; every
projection and norm used for enumeration is converted to an enclosing floating
interval, with directed rounding during sphere pruning. The normalized box
is contained in the sphere of squared radius dimension/4. Enumerate every
lattice point in that sphere, derive the initial RNG state, and test it against
*all* observations using exact modular arithmetic. Candidates from the
enclosing sphere outside the observation box are therefore rejected.

## API

- DungeonLattice.recover(observations, maxNodes, maxCandidates, cancelled)
  accepts indexed, positive-draw observations of 1–30 leading bits with
  inclusive value ranges. For dungeon floor reversal it selects exact
  observations, up to 24 dimensions / approximately 56 known bits.
- DungeonFloor.recover(x, y, z, order, skippedDraws, plain, nodeLimit,
  candidateLimit, cancelled) constructs the explicit schedule for three
  position draws and a floor pattern. x and z are chunk-local 0–15 values,
  y is 0–255; true is the observed plain block, false the observed nonzero draw.
  The caller selects X_Y_Z or X_Z_Y and the number of intervening draws.
- Result.states contains pre-first-draw internal states. To initialize Java
  Random, use DungeonLattice.externalSeed(state), which removes Java Random's
  constructor scrambling. This is **not** a world or population seed.
- COMPLETE means enumeration finished within limits. Other result statuses
  distinguish insufficient exact information, cancellation, search limits or
  a numerical/basis failure; partial results must not be treated as exhaustive.

## Integration boundary

The lattice returns pre-draw states, not world seeds. The integrated historical
caller verifies the appropriate coordinate and floor-draw schedule and reverses
the population seed. The bounded draw helper verifies non-power-of-two draws
with rejection sampling. Modern decorator observations are used to evaluate
candidate seeds using the installed game's generation schedule.

## Tests

Run tests/dungeon/run.sh from the source tree (Java 9+ compiler with
Java 8 release target). It uses the JDK alone. The regression suite generates
known observations using java.util.Random, verifies every returned state,
tests contradictory evidence, skipped draws, cancellation and limits, and
compares whole candidate sets with an exhaustive independent Java Random
oracle over more than six million states. No reference seedfinder
implementation or dependency is used by the targeted tests.
