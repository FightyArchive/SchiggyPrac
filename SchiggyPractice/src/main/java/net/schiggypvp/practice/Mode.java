package net.schiggypvp.practice;

/** In welchem Zustand sich ein Spieler gerade befindet. */
public enum Mode {
    LOBBY,      // normaler Server (Lobby, Queue, Partys)
    DUEL,       // in einem Duell
    SPECTATE,   // schaut einem Duell zu
    PRACTICE,   // Practice-Modus (/prac)
    EDITOR      // Kit-Editor
}
