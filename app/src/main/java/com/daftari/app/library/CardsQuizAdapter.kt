package com.daftari.app.library

import com.daftari.app.tools.CardsScreen

/**
 * وصلة محرّك الاختبار (KNOW-76) ببطاقات `CardsScreen` الموجودة.
 * المحرك نفسه نقي ومش معتمد على شاشة، والوصلة دي بس بتحوّل النوع.
 */
fun cardsForQuiz(cards: List<CardsScreen.Card>): List<CardsQuiz.QuizCard> =
    cards.map { CardsQuiz.QuizCard(it.id, it.prompt, it.answer) }
