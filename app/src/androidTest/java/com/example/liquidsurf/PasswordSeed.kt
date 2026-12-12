package com.example.liquidsurf

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.liquidsurf.data.PasswordStore
import org.junit.Test
import org.junit.runner.RunWith

/** Not a test: leaves a few made-up logins on the emulator to look at (run by hand, removed with PasswordTest). */
@RunWith(AndroidJUnit4::class)
class PasswordSeed {
    @Test fun seed() {
        val csv = "name,url,username,password,note\n" +
            "GitHub,https://github.com/login,mira,Kp7-mQ2x-Lw9tRe4A,\nNetflix,https://www.netflix.com/,mira@mail.test,Zr4#nB8v-Tq3yHs6,\nReddit,https://www.reddit.com/,mira_m,Hd9_cF5w-Xe2kPm7,\n" +
            "Spotify,https://accounts.spotify.com/,mira,Wv6-jN3q-Rb8sYt2,\nAmazon,https://www.amazon.com/,mira@mail.test,Gm2!tL7z-Ca9hDx5,\nNotion,https://www.notion.so/,mira@mail.test,Qy8-pK4r-Ue3nVf6,\nDropbox,https://www.dropbox.com/,mira,Bt5@xS9d-Jh2gLc7,\n"
        PasswordStore.importCsv(Harness.context, csv)
    }
}
