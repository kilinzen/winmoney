package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.ui.CryptoViewModel
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun testViewModelInit() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = CryptoViewModel(app)
    assertNotNull(viewModel)
    println("ViewModel initialized successfully!")
  }
}
