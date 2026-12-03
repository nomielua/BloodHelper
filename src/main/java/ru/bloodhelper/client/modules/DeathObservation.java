package ru.bloodhelper.client.modules;

/** Observes a local player's alive-to-dead edge, never infers a death from respawning. */
public final class DeathObservation<T> {
    private Object player;
    private T lastAlive;
    private boolean alive;

    public T sample(Object currentPlayer, boolean currentAlive, T currentSnapshot) {
        if (player != currentPlayer) {
            player = currentPlayer;
            alive = false;
            lastAlive = null;
        }
        if (currentAlive) {
            alive = true;
            lastAlive = currentSnapshot;
            return null;
        }
        T death = alive ? lastAlive : null;
        alive = false;
        return death;
    }

    public void reset() { player = null; lastAlive = null; alive = false; }
}
