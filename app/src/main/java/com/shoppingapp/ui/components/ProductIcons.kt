package com.shoppingapp.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BakeryDining
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Egg
import androidx.compose.material.icons.outlined.EmojiFoodBeverage
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.Grass
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Icecream
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.LocalPizza
import androidx.compose.material.icons.outlined.LunchDining
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.RamenDining
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.RiceBowl
import androidx.compose.material.icons.outlined.Sanitizer
import androidx.compose.material.icons.outlined.SetMeal
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.outlined.Soap
import androidx.compose.material.icons.outlined.SoupKitchen
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsBar
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material.icons.outlined.Yard
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Ürün simgesi: emoji yerine tek renkli, yerel Material vektörü.
 *
 * Simge seçimi ürün türüne göre yapılır; böylece liste sakin ve tutarlı görünür,
 * her ürüne rastgele renk/emoji atanmaz. Fotoğraf varsa yine fotoğraf gösterilir
 * (bkz. ProductThumb). Yeni bir vektör kütüphanesi/ikon paketi eklenmez;
 * `material-icons-extended` zaten projede var.
 */
internal object ProductIcons {

    fun forAvatar(key: String?, categoryId: Long): ImageVector = when (key) {
        null, "" -> forCategory(categoryId)
        "fruit_apple", "fruit_pear", "fruit_banana", "fruit_strawberry", "fruit_grapes",
        "fruit_lemon", "fruit_orange", "fruit_melon", "fruit_peach", "fruit_pineapple",
        "fruit_cherry", "fruit_avocado" -> Icons.Outlined.Eco

        "produce_generic", "veg_tomato", "veg_potato", "veg_carrot", "veg_cucumber",
        "veg_onion", "veg_garlic", "veg_pepper", "veg_broccoli", "veg_leafy",
        "veg_mushroom", "veg_corn", "veg_eggplant" -> Icons.Outlined.Grass

        "herbs", "spices" -> Icons.Outlined.Spa
        "nuts" -> Icons.Outlined.Eco
        "olive_oil" -> Icons.Outlined.LocalFlorist
        "bread", "bread_rolls", "croissant", "pretzel" -> Icons.Outlined.BakeryDining
        "meat", "chicken", "deli" -> Icons.Outlined.Restaurant
        "fish", "seafood", "cheese", "sushi" -> Icons.Outlined.SetMeal
        "milk", "butter", "yogurt" -> Icons.Outlined.LocalDrink
        "eggs" -> Icons.Outlined.Egg
        "water" -> Icons.Outlined.WaterDrop
        "juice", "softdrink" -> Icons.Outlined.LocalDrink
        "coffee" -> Icons.Outlined.Coffee
        "tea" -> Icons.Outlined.EmojiFoodBeverage
        "beer" -> Icons.Outlined.SportsBar
        "wine" -> Icons.Outlined.WineBar
        "chocolate", "candy", "honey_jam", "cookies" -> Icons.Outlined.Cookie
        "icecream" -> Icons.Outlined.Icecream
        "sweets_cake" -> Icons.Outlined.Cake
        "cereal" -> Icons.Outlined.Grass
        "rice" -> Icons.Outlined.RiceBowl
        "pasta", "noodles" -> Icons.Outlined.RamenDining
        "sauce_can" -> Icons.Outlined.Inventory2
        "chips", "fries" -> Icons.Outlined.Fastfood
        "pizza" -> Icons.Outlined.LocalPizza
        "burger" -> Icons.Outlined.LunchDining
        "soup" -> Icons.Outlined.SoupKitchen
        "cleaning", "cleaning_tools" -> Icons.Outlined.CleaningServices
        "laundry" -> Icons.Outlined.LocalLaundryService
        "paper" -> Icons.Outlined.Receipt
        "trash_bags" -> Icons.Outlined.DeleteSweep
        "soap", "toothcare" -> Icons.Outlined.Soap
        "haircare", "shaving" -> Icons.Outlined.Sanitizer
        "makeup", "clothing" -> Icons.Outlined.Checkroom
        "medicine" -> Icons.Outlined.Medication
        "pet" -> Icons.Outlined.Pets
        "baby" -> Icons.Outlined.ChildCare
        "batteries" -> Icons.Outlined.BatteryFull
        "lightbulb" -> Icons.Outlined.Lightbulb
        "tools" -> Icons.Outlined.Handyman
        "stationery" -> Icons.Outlined.MenuBook
        "flowers", "plant" -> Icons.Outlined.Yard
        "gift" -> Icons.Outlined.CardGiftcard
        else -> forCategory(categoryId)
    }

    fun forCategory(categoryId: Long): ImageVector = when (categoryId) {
        1L -> Icons.Outlined.Eco
        2L -> Icons.Outlined.LocalDrink
        3L -> Icons.Outlined.EmojiFoodBeverage
        4L -> Icons.Outlined.LunchDining
        5L -> Icons.Outlined.CleaningServices
        else -> Icons.Outlined.ShoppingBasket
    }
}
