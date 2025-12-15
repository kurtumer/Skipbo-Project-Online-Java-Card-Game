package Model.Players;

import Model.Board;
import Model.piles.Hand;

public abstract class Player {

    private String name;
    private Hand hand;

    public Player(String name, Hand hand){
        this.name = name;
        this.hand = hand;
    }

    public String getName(){
        return name;
    }

    public Hand getHand(){
        return hand;
    }

    public abstract int determineMove(Board board);

    public void makeMove(Board board){
        int choice = determineMove(board);
    }
}
