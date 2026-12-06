package com.finmate.personal;
import java.util.*;
public class ShoppingParserTest {
    private static void check(String phrase,String... expected) {
        ArrayList<String> actual=ShoppingParser.parse(phrase);
        if(!actual.equals(Arrays.asList(expected)))
            throw new AssertionError("phrase="+phrase+"\nexpected="+Arrays.asList(expected)+"\nactual="+actual);
    }
    public static void main(String[] args){
        check("молоко, хлеб, яйца","молоко","хлеб","яйца");
        check("добавь в список молоко 2 литра хлеб яйца", "молоко 2 литра","хлеб","яйца");
        check("молоко два литра хлеб яйца десять штук картошка три килограмма","молоко два литра","хлеб","яйца десять штук","картошка три килограмма");
        check("хлеб и молоко","хлеб","молоко");
        check("нужно купить влажные салфетки зубную пасту","влажные салфетки","зубную пасту");
        check("молоко потом сыр дальше хлеб","молоко","сыр","хлеб");
        check("два молока три хлеба","два молока","три хлеба");
        check("неизвестный предмет", "неизвестный предмет");
        check("вода 2 бутылки гречка 1 пачка бананы","вода 2 бутылки","гречка 1 пачка","бананы");
        check("молоко, хлеб и сыр","молоко","хлеб","сыр");
        check("МОЛОКО, ХЛЕБ, ЯЙЦА","МОЛОКО","ХЛЕБ","ЯЙЦА");
        check("Молоко хлеб картошка","Молоко","хлеб","картошка");
        System.out.println("ShoppingParser tests passed");
    }
}