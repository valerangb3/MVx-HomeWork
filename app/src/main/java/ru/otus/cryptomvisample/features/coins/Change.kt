package ru.otus.cryptomvisample.features.coins

sealed interface Change {
    data class CoinsLoaded(val groupCoins: List<CoinCategoryState>) : Change
    data class ChangeHighlight(val isChangeHighlight: Boolean) : Change
    data class ChangeFavourite(val coinId: String) : Change
}