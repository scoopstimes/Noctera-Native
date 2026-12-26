package com.januplatforms.noctera.data

object Config {
    /** Project URL Supabase (Project Settings → API), tanpa garis miring di akhir. Contoh: "https://abcdefgh.supabase.co" */
    const val SUPABASE_URL = "https://zjlpnaeeijzhiorzzmlf.supabase.co"

    /**
     * Kunci publishable (`sb_publishable_...`) atau kunci anon lama (`eyJ...`), keduanya bisa — Project Settings → API Keys.
     * Jangan pernah pakai secret / service_role di app. Aman ada di app; data dilindungi RLS di supabase/schema.sql.
     */
    const val SUPABASE_ANON_KEY = "sb_publishable_KPg7kqTsTnZ2pi7gfmNgOQ_tffGn6Sm"

    /** Username dipetakan ke email palsu ini karena Supabase Auth butuh email. Jangan diubah setelah ada akun. */
    const val EMAIL_DOMAIN = "noctera.app"
}
