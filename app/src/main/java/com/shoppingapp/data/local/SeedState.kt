package com.shoppingapp.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Örnek ürünlerin yalnızca ilk kurulumda eklenmesini sağlar.
 *
 * Daha önce her açılışta "ürün tablosu boşsa örnekleri ekle" kontrolü vardı;
 * bu yüzden "Tüm verileri sil" sonrası uygulama yeniden açıldığında demo liste
 * geri geliyordu. Bayrak, silme işleminden sonra da true kalır.
 */
@Singleton
class SeedState @Inject constructor(
    @ApplicationContext context: Context
) {

    private val prefs = context.getSharedPreferences("seed_state", Context.MODE_PRIVATE)

    var isSeeded: Boolean
        get() = prefs.getBoolean(KEY_SEEDED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SEEDED, value).apply()
        }

    /**
     * İlk kurulumda eklenen demo verisinin içerik parmak izi. Senkronizasyon,
     * buna eşit yerel veriyi "kullanıcı verisi" saymaz; böylece yeni telefonda
     * Drive yedeği çakışma üretmeden indirilebilir. Kullanıcı veriye dokunduğu
     * anda parmak izi değişir ve kural devre dışı kalır.
     */
    var seededChecksum: String?
        get() = prefs.getString(KEY_SEEDED_CHECKSUM, null)
        set(value) {
            prefs.edit().putString(KEY_SEEDED_CHECKSUM, value).apply()
        }

    private companion object {
        const val KEY_SEEDED = "seeded"
        const val KEY_SEEDED_CHECKSUM = "seeded_checksum"
    }
}
