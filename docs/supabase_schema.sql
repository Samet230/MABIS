-- ==============================================================================
-- ZooID (MABIS) - Supabase PostgreSQL Veritabanı ve Auth Şeması
-- ==============================================================================
-- Bu SQL betiğini Supabase panelinizdeki "SQL Editor" bölümüne yapıştırıp 
-- "Run" butonuna basarak tek seferde tüm tabloları ve tetikleyicileri oluşturabilirsiniz.

-- 1. KULLANICI PROFİLLERİ TABLOSU (auth.users ile entegre)
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    email TEXT NOT NULL,
    full_name TEXT DEFAULT '',
    role TEXT DEFAULT 'veterinarian' CHECK (role IN ('veterinarian', 'farmer', 'admin', 'inspector')),
    barn_name TEXT DEFAULT 'Yeşil Vadi Damızlık Ahırı - AHIR-1042',
    created_at TIMESTAMPTZ DEFAULT now(),
    updated_at TIMESTAMPTZ DEFAULT now()
);

-- 2. BÜYÜKBAŞ VE EVCİL HAYVAN KÜNYELERİ TABLOSU
CREATE TABLE IF NOT EXISTS public.animals (
    animal_id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    species TEXT NOT NULL DEFAULT 'cattle' CHECK (species IN ('cattle', 'dog', 'cat')),
    breed TEXT NOT NULL DEFAULT 'Simental',
    health_status TEXT NOT NULL DEFAULT 'healthy' CHECK (health_status IN ('healthy', 'sick', 'lost', 'quarantine')),
    quality_score NUMERIC(5, 4) DEFAULT 0.9500,
    registration_date TEXT NOT NULL,
    barn_name TEXT DEFAULT 'Yeşil Vadi Damızlık Ahırı - AHIR-1042',
    template_count INTEGER DEFAULT 3,
    notes TEXT DEFAULT '',
    photo_url TEXT,
    owner_id UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ DEFAULT now(),
    updated_at TIMESTAMPTZ DEFAULT now()
);

-- 3. BİYOMETRİK ÖZNİTELİK VE ŞABLON VERİLERİ (Varyant A: LBP / GLCM)
CREATE TABLE IF NOT EXISTS public.biometric_features (
    feature_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    animal_id TEXT NOT NULL REFERENCES public.animals(animal_id) ON DELETE CASCADE,
    species TEXT NOT NULL DEFAULT 'cattle',
    method TEXT NOT NULL DEFAULT 'lbp_glcm_fusion',
    feature_bytes BYTEA,
    feature_shape TEXT DEFAULT '(128,)',
    feature_dtype TEXT DEFAULT 'float32',
    metadata_json JSONB DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ DEFAULT now()
);

-- 4. DENETİM İZİ VE SİSTEM GÜNLÜĞÜ (Audit Logs - FR-10)
CREATE TABLE IF NOT EXISTS public.audit_logs (
    log_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    timestamp TIMESTAMPTZ DEFAULT now(),
    action_type TEXT NOT NULL CHECK (action_type IN ('REGISTER', 'VERIFY', 'IDENTIFY', 'UPDATE', 'DELETE')),
    animal_id TEXT NOT NULL,
    species TEXT NOT NULL DEFAULT 'cattle',
    operator_id TEXT DEFAULT 'system',
    details_json JSONB DEFAULT '{}'::jsonb
);

-- 5. İNDEKSLER (Yüksek Performanslı Arama ve Eşleştirme İçin)
CREATE INDEX IF NOT EXISTS idx_animals_species ON public.animals(species);
CREATE INDEX IF NOT EXISTS idx_animals_barn ON public.animals(barn_name);
CREATE INDEX IF NOT EXISTS idx_animals_health ON public.animals(health_status);
CREATE INDEX IF NOT EXISTS idx_features_animal ON public.biometric_features(animal_id);
CREATE INDEX IF NOT EXISTS idx_audit_animal ON public.audit_logs(animal_id);
CREATE INDEX IF NOT EXISTS idx_audit_time ON public.audit_logs(timestamp DESC);

-- 6. ROW LEVEL SECURITY (RLS) POLİTİKALARI
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.animals ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.biometric_features ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.audit_logs ENABLE ROW LEVEL SECURITY;

-- Okuma/Yazma Politikaları (Kullanıcılar kendi ahır/verilerine veya yetkili kayıtlara erişebilir)
CREATE POLICY "Public Read Profiles" ON public.profiles FOR SELECT USING (true);
CREATE POLICY "Users Update Own Profile" ON public.profiles FOR UPDATE USING (auth.uid() = id);

CREATE POLICY "Public Read Animals" ON public.animals FOR SELECT USING (true);
CREATE POLICY "Authenticated Insert Animals" ON public.animals FOR INSERT WITH CHECK (true);
CREATE POLICY "Authenticated Update Animals" ON public.animals FOR UPDATE USING (true);
CREATE POLICY "Authenticated Delete Animals" ON public.animals FOR DELETE USING (true);

CREATE POLICY "Public Read Features" ON public.biometric_features FOR SELECT USING (true);
CREATE POLICY "Authenticated Insert Features" ON public.biometric_features FOR INSERT WITH CHECK (true);

CREATE POLICY "Public Read Audit" ON public.audit_logs FOR SELECT USING (true);
CREATE POLICY "Public Insert Audit" ON public.audit_logs FOR INSERT WITH CHECK (true);

-- 7. YENİ KULLANICI KAYDINDA PROFİL OTOMATİK OLUŞTURMA TETİKLEYİCİSİ (Trigger)
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER AS $$
BEGIN
    INSERT INTO public.profiles (id, email, full_name, role, barn_name)
    VALUES (
        NEW.id,
        NEW.email,
        COALESCE(NEW.raw_user_meta_data->>'full_name', ''),
        COALESCE(NEW.raw_user_meta_data->>'role', 'veterinarian'),
        COALESCE(NEW.raw_user_meta_data->>'barn_name', 'Yeşil Vadi Damızlık Ahırı - AHIR-1042')
    );
    RETURN NEW;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- 8. BAŞLANGIÇ TOHUM VERİLERİ (Örnek Damızlık Sığır Kayıtları)
INSERT INTO public.animals (animal_id, name, species, breed, health_status, quality_score, registration_date, barn_name, template_count, notes)
VALUES 
    ('TR-06-89412', 'Sarıkız', 'cattle', 'Simental Damızlık', 'healthy', 0.9640, '05.10.2026 14:20', 'Yeşil Vadi Damızlık Ahırı - AHIR-1042', 3, 'Burun deseni yüksek netlikte başarıyla kaydedildi.'),
    ('TR-34-10294', 'Alabaş', 'cattle', 'Montofon', 'healthy', 0.9480, '06.10.2026 11:15', 'Yeşil Vadi Damızlık Ahırı - AHIR-1042', 3, 'Rutin aşı ve biyometrik teyit tamamlandı.'),
    ('TR-16-55421', 'Gülfem', 'cattle', 'Holstein', 'quarantine', 0.9250, '07.10.2026 09:30', 'Yeşil Vadi Damızlık Ahırı - AHIR-1042', 3, 'Rutin sağlık kontrolü için karantina gözleminde.')
ON CONFLICT (animal_id) DO NOTHING;
