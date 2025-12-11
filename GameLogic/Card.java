package GameLogic;

public class Card {
    private int cardNumber;

    public int getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(int cardNumber) {
        this.cardNumber = cardNumber;
    }

    public CardColor getCardColor() {
        return cardColor;
    }

    public void setCardColor(CardColor cardColor) {
        this.cardColor = cardColor;
    }

    public enum CardColor {BLUE, RED, YELLOW, GREEN, WILD}
    private CardColor cardColor;

    public Card(int cardNumber, CardColor cardColor){
        setCardNumber(cardNumber);
        setCardColor(cardColor);
    }

    public boolean isWild(){
        return getCardColor() == CardColor.WILD;
    }
}
