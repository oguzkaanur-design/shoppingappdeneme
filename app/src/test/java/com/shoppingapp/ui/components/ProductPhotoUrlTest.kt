package com.shoppingapp.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProductPhotoUrlTest {

    @Test
    fun `https adresi fotoğraf olarak kullanılır`() {
        assertEquals("https://images.example/p.jpg", productPhotoUrl(" https://images.example/p.jpg "))
    }

    @Test
    fun `boş ve düz http adresi fotoğraf sayılmaz`() {
        assertNull(productPhotoUrl(null))
        assertNull(productPhotoUrl(""))
        assertNull(productPhotoUrl("   "))
        // Android cleartext'i engeller: yüklense de boş kare kalırdı.
        assertNull(productPhotoUrl("http://images.example/p.jpg"))
    }
}
