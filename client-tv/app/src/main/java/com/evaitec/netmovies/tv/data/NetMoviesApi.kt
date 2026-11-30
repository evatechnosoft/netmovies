package com.evaitec.netmovies.tv.data

import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface NetMoviesApi {

    // Yerel OTA: sunucuda APK varsa sürümü ve LAN indirme adresi.
    @GET("api/v1/app_update")
    suspend fun appUpdate(): AppUpdateResponse

    @GET("api/v1/aggregate_new")
    suspend fun aggregateNew(
        @Query("type") type: String = "movie",
        @Query("page") page: Int = 1,
    ): AggregateResponse

    // encoded = true: item.url zaten quote_plus ile kodlanmış geliyor; Retrofit yeniden
    // kodlamasın (web akışı da bu değeri olduğu gibi query'de geçiriyor). Oynatma
    // uçtan uca test edilince bu varsayım doğrulanmalı — çift-kodlama sorunu çıkarsa
    // encoded=false'a çevir veya URLDecoder ile bir tur çöz.
    // Oynatma kaynağı zinciri TEK uçta: seçili sağlayıcı → bölüm çözme →
    // alternatif sağlayıcılar → dil sıralaması. İstemci yalnız tüketir.
    // mode=fast: sadece seçili sağlayıcı (ilk oynatma beklemesin)
    // mode=full: alternatifler dahil (oynarken arka planda çağrılır)
    @GET("api/v1/resolve_sources")
    suspend fun resolveSources(
        @Query("plugin") plugin: String,
        @Query("encoded_url", encoded = true) encodedUrl: String,
        @Query("title") title: String? = null,
        @Query("episode") episode: Int = 0,
        @Query("mode") mode: String = "full",
        // Real episode/season number: providers' lists start at different episodes.
        @Query("episode_no") episodeNo: Int? = null,
        @Query("season_no") seasonNo: Int? = null,
        // "1" = external player: server proxies every source (VLC can't send headers).
        @Query("harici") harici: String? = null,
    ): ResolveResponse

    @GET("api/v1/load_links")
    suspend fun loadLinks(
        @Query("plugin") plugin: String,
        @Query("encoded_url", encoded = true) encodedUrl: String,
    ): LinksResponse

    // Bölüm işaretleri: açılış şarkısı ve jenerik başlangıcı. Altyazı sunucuda
    // ayrıştırılır, TV'ye yalnız üç sayı gelir.
    @GET("api/v1/markers")
    suspend fun markers(
        @Query("url") subtitleUrl: String,
        @Query("duration") durationSeconds: Double,
    ): MarkersResponse

    // Eklenti/kategori tarayıcı: tüm eklentiler + kategori haritaları.
    @GET("api/v1/get_all_plugins")
    suspend fun getAllPlugins(): PluginsResponse

    // Seçilen kategorinin içerikleri. encoded_url/encoded_category zaten quote_plus
    // kodlu (get_all_plugins'ten geliyor) → Retrofit yeniden kodlamasın.
    @GET("api/v1/get_main_page")
    suspend fun getMainPage(
        @Query("plugin") plugin: String,
        @Query("page") page: Int = 1,
        @Query("encoded_url", encoded = true) encodedUrl: String,
        @Query("encoded_category", encoded = true) encodedCategory: String,
    ): MainPageResponse

    // Bir dizinin EN ZENGIN bolum listesi: ayni baslik tum saglayicilarda aranir,
    // en cok bolumu olan liste (ve o saglayicinin adresi) doner. OYNATICI
    // ACILISINDA CAGIRMA — tum saglayicilari taramak saniyeler suruyor; yalniz
    // Bolumler sekmesi acilinca sorulur.
    @GET("api/v1/episodes_best")
    suspend fun episodesBest(
        @Query("title") title: String,
        @Query("plugin") plugin: String,
        @Query("encoded_url", encoded = true) encodedUrl: String,
    ): EpisodesBestResponse

    // Takip edilen dizilerin yayinlanmis ama IZLENMEMIS bolumleri. Yanit ajanda
    // ile ayni sekilde gelir (tek "gun" grubu) — ekran ayni cizimi kullanir.
    @GET("api/v1/unwatched")
    suspend fun unwatched(): AgendaResponse

    // TÜM kaynaklarda tek istekle arama. Süzme (sorguyu yok sayan kaynağı eleme),
    // arama varyantları ve Özel Koleksiyon'u dışarıda tutma SUNUCUDA yapılır —
    // istemci eklenti eklenti `/search` çağırdığında bunların hiçbiri uygulanmıyor,
    // "walking dead city" araması alakasız dizi listesi döndürüyordu.
    @GET("api/v1/search_all")
    suspend fun searchAll(
        @Query("query") query: String,
        // group=1: aynı içerik tek satır, sağlayıcılar `providers` altında.
        // Telefon arama ekranı böyle ister; TV Gözat düz listeyi kullanmaya devam eder.
        @Query("group") group: Int? = null,
        // YouTube araması: "0" (sunucu varsayılanı) | "video" | "liste" (oynatma listesi).
        @Query("yt") yt: String? = null,
        // "youtube": sağlayıcılar sorulmaz (Gözat'ta YouTube seçiliyken arama).
        @Query("sadece") sadece: String? = null,
    ): MainPageResponse

    // Benzer yapımlar (TMDB). Katalog ucu değil: sonuç başlıkları aramaya beslenir.
    // Dizinin takvimi (TMDB): son yayınlanan ve sıradaki bölüm — pad'in Özet'i.
    @GET("api/v1/show_schedule")
    suspend fun showSchedule(@Query("title") title: String): ShowScheduleResponse

    // Film serileri (franchise, TMDB koleksiyonları) — Gözat'ta "Seriler" sekmesi.
    @GET("api/v1/film_serileri")
    suspend fun filmSerileri(): FilmSerileriResponse

    @GET("similar")
    suspend fun similar(
        @Query("title") title: String,
        @Query("type") type: String = "",
    ): SimilarResponse

    // Tek eklentide arama — ham liste, süzme YOK. Yeni yerde kullanma.
    @GET("api/v1/search")
    suspend fun search(
        @Query("plugin") plugin: String,
        @Query("query") query: String,
    ): MainPageResponse

    // ------------------------------------------------------------ İzleme senkronu
    // Sunucu SQLite'ta tutar → TV, telefon ve web aynı listeyi görür.
    // POST'lar gövdesiz: stream middleware (Core/Modules/_istek.py) ÖNCE query
    // params'a bakar, JSON/form'a sonra düşer.
    @GET("api/v1/continue_watching")
    suspend fun continueWatching(@Query("limit") limit: Int = 20): ProgressListResponse

    /** İzlediklerim: bitirilmiş kayıtlar (continue_watching'in tersi). */
    @GET("api/v1/watched")
    suspend fun watched(@Query("limit") limit: Int = 30): ProgressListResponse

    @GET("api/v1/progress")
    suspend fun getProgress(
        @Query("title") title: String,
        @Query("media_type") mediaType: String = "",
    ): ProgressResponse

    @POST("api/v1/progress")
    suspend fun saveProgress(
        @Query("title") title: String,
        @Query("plugin") plugin: String,
        @Query("poster") poster: String = "",
        @Query("media_type") mediaType: String = "",
        @Query("content_url") contentUrl: String = "",
        @Query("episode") episode: String = "",
        @Query("position_seconds") positionSeconds: Double = 0.0,
        @Query("duration_seconds") durationSeconds: Double = 0.0,
    ): OkResponse

    // Devam Et'ten toplu silme. `contentKeys` virgülle ayrılmış content_key listesi.
    @POST("api/v1/progress/delete")
    suspend fun deleteProgress(@Query("content_keys") contentKeys: String): OkResponse

    @GET("api/v1/favorites")
    suspend fun favorites(): ProgressListResponse

    // İdempotent ekleme — yerelde birikmiş favorileri sunucuya taşırken kullanılır
    // (toggle kullanılsa zaten kayıtlı olanı SİLERDİ).
    @POST("api/v1/favorites")
    suspend fun addFavorite(
        @Query("title") title: String,
        @Query("plugin") plugin: String,
        @Query("poster") poster: String = "",
        @Query("media_type") mediaType: String = "",
        @Query("content_url") contentUrl: String = "",
    ): OkResponse

    @POST("api/v1/favorites/toggle")
    suspend fun toggleFavorite(
        @Query("title") title: String,
        @Query("plugin") plugin: String,
        @Query("poster") poster: String = "",
        @Query("media_type") mediaType: String = "",
        @Query("content_url") contentUrl: String = "",
    ): OkResponse

    // Merkezi ayarlar — gizli/yetişkin kaynak listesi tek yerden (web /admin).
    // `/api/admin/config` DEĞİL: orası ADMIN_PASS ile korunuyor, istemci parolayı
    // taşımadığı için 401 alıp sessizce yerleşik listeye düşüyordu. Bu uç salt-okunur
    // ve yalnız istemcinin ihtiyacı olan alanları verir.
    @GET("api/v1/client_config")
    suspend fun clientConfig(): ClientConfigResponse

    // "TV'de oynat": telefon komutu bırakır, TV yoklayıp açar. Yansıtma değil —
    // akışı yine TV çözer (kalite/kaynak zinciri TV'de kalır).
    // `wait`: sunucu komut gelene kadar bağlantıyı açık tutar (uzun-yoklama).
    // D-pad'in kumanda gibi hissettirmesi buna bağlı — 4 sn'lik turlarla her tuş
    // ortalama iki saniye gecikiyordu. Sunucu tavanı 25 sn (`remote.py: _MAX_WAIT`).
    @GET("api/v1/remote/poll")
    suspend fun remotePoll(@Query("wait") wait: Int = 0): RemoteCommandResponse

    // Ağ imleci: hareket gelene kadar bekler; x/y imlecin şimdiki yeri (tıklama orada olur).
    @GET("api/v1/remote/imlec")
    suspend fun remoteImlec(
        @Query("wait") wait: Int,
        @Query("x") x: Int,
        @Query("y") y: Int,
    ): ImlecResponse

    // Telefon/tablet bu uygulamadan gönderir; televizyon yoklayıp açar.
    @POST("api/v1/remote/play")
    suspend fun remotePlay(
        @Query("plugin") plugin: String,
        @Query("url") url: String,
        @Query("title") title: String = "",
        @Query("poster") poster: String = "",
        // Telefonda bölüm seçildiyse 0 tabanlı sıra; -1 = TV karar versin
        // (dizide başlangıç paneli açılır).
        @Query("episode") episode: Int = -1,
    ): OkResponse

    // Televizyon oynatırken birkaç saniyede bir bildirir: telefon kumandasındaki
    // "şu an oynayan" şeridi (ad, geçen/kalan süre, ilerleme) buradan beslenir.
    @POST("api/v1/remote/state")
    suspend fun remoteState(
        @Query("title") title: String,
        @Query("position") position: Double,
        @Query("duration") duration: Double,
        @Query("playing") playing: Boolean,
        @Query("plugin") plugin: String = "",
        @Query("url") url: String = "",
        @Query("poster") poster: String = "",
    ): OkResponse

    // Serbest metni niyete çevirir (Gemini). Tuş/oynatma niyetlerini uç kendisi
    // kuyruğa yazar — dönen yanıta bakıp ikinci bir komut GÖNDERME.
    @POST("api/v1/voice")
    suspend fun voice(@Body body: Map<String, String>): OkResponse

    // Kişisel ayarlar (buton eşleme vb.) — cihazda değil sunucuda. Uygulamayı
    // yeniden kurmak ya da başka bir TV'den girmek ayarları sıfırlamasın.
    @GET("api/v1/prefs")
    suspend fun prefsGet(): PrefsResponse

    // Sağlayıcı puanı (oynatma başarısı): Gözat'ta elle dizilmemiş çiplerin sırası.
    @GET("api/v1/source_score")
    suspend fun sourceScore(): SourceScoreResponse

    @POST("api/v1/prefs")
    suspend fun prefsPost(@Body body: Map<String, String>): OkResponse

    // Oynatma denemesinin sonucu: sunucu tarama sırasını buna göre kuruyor.
    // Sunucu "link buldum" der ama gerçekten açıldığı yalnız burada bilinir.
    @POST("api/v1/source_event")
    suspend fun sourceEvent(@Body body: SourceEvent): OkResponse

    // Oynatma günlüğü sunucuya: kumandayla satır satır gezilemeyen rapor
    // tarayıcıdan okunur (GET /api/v1/client_log → düz metin).
    // Kayıtlar: sunucu bölümü/filmi kendi diskine indirir, hazır olunca
    // resolve_sources ilk kaynak olarak onu verir (internetsiz oynar).
    @GET("api/v1/kayitlar")
    suspend fun kayitlar(): KayitlarResponse

    @POST("api/v1/kayitlar/ekle")
    suspend fun kayitEkle(
        @Query("plugin") plugin: String,
        @Query("content_url") contentUrl: String,
        @Query("item_url") itemUrl: String,
        @Query("title") title: String,
        @Query("poster") poster: String = "",
        @Query("media_type") mediaType: String = "",
        @Query("episode") episode: Int = 0,
        @Query("episode_no") episodeNo: Int? = null,
        @Query("season_no") seasonNo: Int? = null,
        @Query("episode_ref") episodeRef: String = "",
    ): KayitEkleResponse

    @POST("api/v1/kayitlar/sil")
    suspend fun kayitSil(@Query("id") id: String): OkResponse

    @POST("api/v1/kayitlar/otomatik")
    suspend fun kayitOtomatik(): OkResponse

    @POST("api/v1/client_log")
    suspend fun clientLog(@Body body: Map<String, List<String>>): OkResponse

    // Cihaz üstü YZ kaydı: bu telefon Gemini Nano'yu destekliyor mu (teşhis).
    // Sunucu /data/yz_cihazlar.json'a yazar; GET aynı listeyi döner.
    @POST("api/v1/yz/cihaz")
    suspend fun yzCihaz(@Body body: Map<String, String>): OkResponse

    // Canlı kanallar — tek uç, 170+ kanal (M3U listeleri).
    @GET("api/v1/quick_channels")
    suspend fun quickChannels(): ChannelsResponse

    // Takip listesi + yayın takvimi (sonraki bölüm günü sunucuda TMDB'den gelir).
    @GET("api/v1/following")
    suspend fun following(): FollowingResponse

    // Ajanda: "bu hafta ne var". `view` = week | month.
    @GET("api/v1/agenda")
    suspend fun agenda(@Query("view") view: String = "week"): AgendaResponse

    // Bölüm özetleri (TMDB). Sağlayıcılarda özet yok; sezon başına tek istek.
    @GET("api/v1/episode_overviews")
    suspend fun episodeOverviews(
        @Query("title") title: String,
        @Query("season") season: Int,
    ): OverviewsResponse

    // Kullanıcı listeleri: "izlenecek" ve "takip". Satırlar favorilerle aynı
    // şekli taşıyor (content_key/plugin/title/poster/content_url).
    @GET("api/v1/lists/{list_name}")
    suspend fun userList(
        @Path("list_name") listName: String,
        @Query("limit") limit: Int = 100,
    ): ProgressListResponse

    @POST("api/v1/lists/toggle")
    suspend fun toggleList(
        @Query("list_name") listName: String,
        @Query("title") title: String,
        @Query("plugin") plugin: String,
        @Query("poster") poster: String = "",
        @Query("media_type") mediaType: String = "serie",
        @Query("content_url") contentUrl: String = "",
    ): OkResponse

    // Yönetim paneli ayarları. Ham JsonObject: sunucu POST edilen gövdeyi olduğu gibi
    // yazıyor, kısmi gövde göndermek featured/custom_repos gibi alanları silerdi.
    // Tam config okunup yalnız ilgili alan değiştirilir.
    @GET("api/admin/config")
    suspend fun adminConfig(): JsonObject

    @POST("api/admin/config")
    suspend fun saveAdminConfig(@Body body: JsonObject): JsonObject

    // Dizi detayları ve bölüm listesi (dizi linki seçildiğinde bölümleri listelemek için)
    // `title`/`type` isteğe bağlı: kayıtlı adres çürüdüğünde (sağlayıcı domain
    // değiştirdi ya da kayıt bölüm sayfasını tutuyor) sunucu aynı içeriği
    // başlıktan başka sağlayıcıda bulup döndürür.
    @GET("api/v1/load_item")
    suspend fun loadItem(
        @Query("plugin") plugin: String,
        @Query("encoded_url", encoded = true) url: String,
        @Query("title") title: String? = null,
        @Query("type") type: String? = null,
    ): ItemResponse

    // Profil: cihaz X-NM-Cihaz yollar; `current` null ise açılışta seçim + PIN.
    @GET("api/v1/profil")
    suspend fun profil(@Query("label") label: String): ProfilResponse

    // Yeni cihazın tek seferlik PIN'i: eşleşen profil (ör. Dean) bu cihaza atanır.
    @POST("api/v1/profil/pin")
    suspend fun profilPin(@Body body: Map<String, String>): ProfilResponse
}
