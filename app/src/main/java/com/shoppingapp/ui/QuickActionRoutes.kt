package com.shoppingapp.ui

/**
 * Bildirimden veya kısayoldan gelen küçük rota sözleşmesi.
 *
 * `EXTRA_ROUTE` ile gelen değer [AppNavigation]'da bu sabitlerle karşılaştırılır;
 * böylece rota adları tek yerde durur. (Eskiden hızlı eylem widget'ıyla
 * paylaşılıyordu; o widget kaldırıldı, sözleşme burada kaldı.)
 */
object QuickActionRoutes {
    const val ADD_PRODUCT = "add_product"
    const val TODAY = "home"
}
