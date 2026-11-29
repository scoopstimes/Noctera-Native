package id.lyytzy.music.data

object Config {
    /** Project URL Supabase (Project Settings → API), tanpa garis miring di akhir. Contoh: "https://abcdefgh.supabase.co" */
    const val SUPABASE_URL = "https://msgzzmakjlixxwluxrfv.supabase.co"

    /** Kunci "anon" / "publishable" (Project Settings → API). Aman ada di app; data dilindungi RLS di supabase/schema.sql. */
    const val SUPABASE_ANON_KEY = "sb_publishable_c901WlE7vO_Zbwbqdd_XpA_PwAz9ncK"

    /** Username dipetakan ke email palsu ini karena Supabase Auth butuh email. Jangan diubah setelah ada akun. */
    const val EMAIL_DOMAIN = "lyytzy.app"
}
