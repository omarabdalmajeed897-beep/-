package com.nooralislam.app.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object QuranRepository {
    private val gson = Gson()

    @Volatile private var surahsCache: List<SurahMeta>? = null
    @Volatile private var quranCache: Map<String, List<OfflineAyah>>? = null
    @Volatile private var recitersCache: List<ReciterInfo>? = null
    @Volatile private var prophetsCache: List<ProphetStory>? = null
    @Volatile private var sahabaCache: List<SahabiStory>? = null
    @Volatile private var quizCache: List<QuizStage>? = null
    @Volatile private var puzzlesCache: List<VersePuzzle>? = null
    @Volatile private var adhkarCache: AdhkarBundle? = null
    @Volatile private var namesCache: List<NameOfAllah>? = null
    @Volatile private var hadithsCache: List<HadithItem>? = null
    @Volatile private var citiesCache: CitiesBundle? = null

    private fun readAsset(context: Context, name: String): String {
        return context.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    fun getSurahs(context: Context): List<SurahMeta> {
        surahsCache?.let { return it }
        val type = object : TypeToken<List<SurahMeta>>() {}.type
        val list: List<SurahMeta> = gson.fromJson(readAsset(context, "surahs.json"), type)
        surahsCache = list
        return list
    }

    fun getQuran(context: Context): Map<String, List<OfflineAyah>> {
        quranCache?.let { return it }
        val type = object : TypeToken<Map<String, List<OfflineAyah>>>() {}.type
        val map: Map<String, List<OfflineAyah>> = gson.fromJson(readAsset(context, "quran.json"), type)
        quranCache = map
        return map
    }

    fun getReciters(context: Context): List<ReciterInfo> {
        recitersCache?.let { return it }
        val type = object : TypeToken<List<ReciterInfo>>() {}.type
        val list: List<ReciterInfo> = gson.fromJson(readAsset(context, "reciters.json"), type)
        recitersCache = list
        return list
    }

    fun getProphets(context: Context): List<ProphetStory> {
        prophetsCache?.let { return it }
        val type = object : TypeToken<List<ProphetStory>>() {}.type
        val list: List<ProphetStory> = gson.fromJson(readAsset(context, "prophets.json"), type)
        prophetsCache = list
        return list
    }

    fun getSahaba(context: Context): List<SahabiStory> {
        sahabaCache?.let { return it }
        val type = object : TypeToken<List<SahabiStory>>() {}.type
        val list: List<SahabiStory> = gson.fromJson(readAsset(context, "sahaba.json"), type)
        sahabaCache = list
        return list
    }

    fun getQuizStages(context: Context): List<QuizStage> {
        quizCache?.let { return it }
        val type = object : TypeToken<List<QuizStage>>() {}.type
        val list: List<QuizStage> = gson.fromJson(readAsset(context, "quiz_stages.json"), type)
        quizCache = list
        return list
    }

    fun getVersePuzzles(context: Context): List<VersePuzzle> {
        puzzlesCache?.let { return it }
        val type = object : TypeToken<List<VersePuzzle>>() {}.type
        val list: List<VersePuzzle> = gson.fromJson(readAsset(context, "verse_puzzles.json"), type)
        puzzlesCache = list
        return list
    }

    fun getAdhkar(context: Context): AdhkarBundle {
        adhkarCache?.let { return it }
        val bundle = gson.fromJson(readAsset(context, "adhkar.json"), AdhkarBundle::class.java)
        adhkarCache = bundle
        return bundle
    }

    fun getNamesOfAllah(context: Context): List<NameOfAllah> {
        namesCache?.let { return it }
        val type = object : TypeToken<List<NameOfAllah>>() {}.type
        val list: List<NameOfAllah> = gson.fromJson(readAsset(context, "names_of_allah.json"), type)
        namesCache = list
        return list
    }

    fun getHadiths(context: Context): List<HadithItem> {
        hadithsCache?.let { return it }
        val type = object : TypeToken<List<HadithItem>>() {}.type
        val list: List<HadithItem> = gson.fromJson(readAsset(context, "hadiths.json"), type)
        hadithsCache = list
        return list
    }

    fun getCities(context: Context): CitiesBundle {
        citiesCache?.let { return it }
        val bundle = gson.fromJson(readAsset(context, "cities.json"), CitiesBundle::class.java)
        citiesCache = bundle
        return bundle
    }
}
