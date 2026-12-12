package app.pocketclaude

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import okhttp3.OkHttpClient
import app.pocketclaude.data.Prefs
import java.util.concurrent.TimeUnit

class PocketClaudeApplication : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader {
        val prefs = Prefs(this)
        val client = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = prefs.token
                val request = if (token.isBlank()) {
                    chain.request()
                } else {
                    chain.request().newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                }
                chain.proceed(request)
            }
            .build()
        return ImageLoader.Builder(this)
            .okHttpClient(client)
            .crossfade(true)
            .build()
    }
}
