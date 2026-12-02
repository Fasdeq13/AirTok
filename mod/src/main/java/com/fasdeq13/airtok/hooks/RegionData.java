package com.fasdeq13.airtok.hooks;

import com.fasdeq13.airtok.core.Prefs;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class RegionData {

    public static final class Region {
        public final String iso;
        public final String nameRu;
        public final String mccmnc;
        public final String carrier;

        public Region(String iso, String nameRu, String mccmnc, String carrier) {
            this.iso = iso;
            this.nameRu = nameRu;
            this.mccmnc = mccmnc;
            this.carrier = carrier;
        }
    }

    public static final Region[] ALL = new Region[] {
        new Region("kz", "Казахстан", "40101", "Kcell"),
        new Region("ru", "Россия", "25001", "MTS"),
        new Region("us", "США", "310410", "AT&T"),
        new Region("gb", "Великобритания", "23415", "Vodafone UK"),
        new Region("de", "Германия", "26201", "Telekom.de"),
        new Region("fr", "Франция", "20801", "Orange F"),
        new Region("nl", "Нидерланды", "20408", "KPN"),
        new Region("jp", "Япония", "44010", "NTT DOCOMO"),
        new Region("kr", "Южная Корея", "45005", "SKTelecom"),
        new Region("tr", "Турция", "28601", "Turkcell"),
        new Region("ae", "ОАЭ", "42402", "Etisalat"),
        new Region("ua", "Украина", "25503", "Kyivstar"),
        new Region("by", "Беларусь", "25701", "A1"),
        new Region("uz", "Узбекистан", "43405", "Ucell"),
        new Region("kg", "Кыргызстан", "43701", "Beeline KG"),
        new Region("tj", "Таджикистан", "43601", "Tcell"),
        new Region("az", "Азербайджан", "40001", "Azercell"),
        new Region("ge", "Грузия", "28201", "MagtiCom"),
        new Region("am", "Армения", "28301", "Team Telecom"),
        new Region("md", "Молдова", "25901", "Orange MD"),
        new Region("pl", "Польша", "26001", "Plus"),
        new Region("cz", "Чехия", "23001", "T-Mobile CZ"),
        new Region("sk", "Словакия", "23101", "Orange SK"),
        new Region("hu", "Венгрия", "21630", "Telekom HU"),
        new Region("ro", "Румыния", "22601", "Vodafone RO"),
        new Region("bg", "Болгария", "28401", "A1 BG"),
        new Region("rs", "Сербия", "22003", "mts"),
        new Region("hr", "Хорватия", "21901", "HT HR"),
        new Region("si", "Словения", "29341", "Telekom Slovenije"),
        new Region("ba", "Босния и Герцеговина", "21890", "BH Telecom"),
        new Region("me", "Черногория", "29701", "Crnogorski Telekom"),
        new Region("mk", "Северная Македония", "29401", "Makedonski Telekom"),
        new Region("al", "Албания", "27602", "Vodafone AL"),
        new Region("gr", "Греция", "20201", "COSMOTE"),
        new Region("it", "Италия", "22201", "TIM"),
        new Region("es", "Испания", "21407", "Movistar"),
        new Region("pt", "Португалия", "26806", "MEO"),
        new Region("be", "Бельгия", "20601", "Proximus"),
        new Region("ch", "Швейцария", "22801", "Swisscom"),
        new Region("at", "Австрия", "23201", "A1"),
        new Region("se", "Швеция", "24001", "Telia"),
        new Region("no", "Норвегия", "24201", "Telenor"),
        new Region("dk", "Дания", "23801", "TDC"),
        new Region("fi", "Финляндия", "24405", "Elisa"),
        new Region("is", "Исландия", "27401", "Siminn"),
        new Region("ie", "Ирландия", "27201", "Vodafone IE"),
        new Region("lu", "Люксембург", "27001", "POST"),
        new Region("ee", "Эстония", "24801", "Telia EE"),
        new Region("lv", "Латвия", "24701", "LMT"),
        new Region("lt", "Литва", "24601", "Omnitel"),
        new Region("ca", "Канада", "302720", "Rogers"),
        new Region("mx", "Мексика", "334020", "Telcel"),
        new Region("br", "Бразилия", "72405", "Claro"),
        new Region("ar", "Аргентина", "722310", "Claro AR"),
        new Region("cl", "Чили", "73001", "Entel"),
        new Region("co", "Колумбия", "732101", "Claro CO"),
        new Region("pe", "Перу", "71610", "Claro PE"),
        new Region("ve", "Венесуэла", "73404", "Movistar VE"),
        new Region("ec", "Эквадор", "74001", "Claro EC"),
        new Region("uy", "Уругвай", "74801", "Antel"),
        new Region("py", "Парагвай", "74404", "Tigo"),
        new Region("bo", "Боливия", "73602", "Entel BO"),
        new Region("cr", "Коста-Рика", "71201", "Kolbi"),
        new Region("pa", "Панама", "71401", "Cable & Wireless"),
        new Region("do", "Доминикана", "37002", "Claro DO"),
        new Region("cu", "Куба", "36801", "Cubacel"),
        new Region("gt", "Гватемала", "70401", "Claro GT"),
        new Region("hn", "Гондурас", "70802", "Tigo HN"),
        new Region("sv", "Сальвадор", "70601", "Claro SV"),
        new Region("ni", "Никарагуа", "71021", "Claro NI"),
        new Region("cn", "Китай", "46000", "China Mobile"),
        new Region("tw", "Тайвань", "46692", "Chunghwa"),
        new Region("hk", "Гонконг", "45400", "CSL"),
        new Region("mo", "Макао", "45501", "CTM"),
        new Region("sg", "Сингапур", "52501", "Singtel"),
        new Region("my", "Малайзия", "50212", "Maxis"),
        new Region("th", "Таиланд", "52001", "AIS"),
        new Region("vn", "Вьетнам", "45204", "Viettel"),
        new Region("id", "Индонезия", "51010", "Telkomsel"),
        new Region("ph", "Филиппины", "51502", "Globe"),
        new Region("in", "Индия", "40445", "Airtel"),
        new Region("pk", "Пакистан", "41001", "Jazz"),
        new Region("bd", "Бангладеш", "47001", "Grameenphone"),
        new Region("lk", "Шри-Ланка", "41302", "Dialog"),
        new Region("np", "Непал", "42901", "Nepal Telecom"),
        new Region("kh", "Камбоджа", "45601", "Cellcard"),
        new Region("la", "Лаос", "45701", "Lao Telecom"),
        new Region("mm", "Мьянма", "41401", "MPT"),
        new Region("mn", "Монголия", "42899", "Mobicom"),
        new Region("au", "Австралия", "50501", "Telstra"),
        new Region("nz", "Новая Зеландия", "53005", "Spark NZ"),
        new Region("sa", "Саудовская Аравия", "42001", "STC"),
        new Region("qa", "Катар", "42701", "Ooredoo"),
        new Region("kw", "Кувейт", "41902", "Zain KW"),
        new Region("bh", "Бахрейн", "42601", "Batelco"),
        new Region("om", "Оман", "42202", "Omantel"),
        new Region("jo", "Иордания", "41601", "Zain JO"),
        new Region("lb", "Ливан", "41501", "Alfa"),
        new Region("il", "Израиль", "42501", "Partner"),
        new Region("eg", "Египет", "60202", "Vodafone EG"),
        new Region("ma", "Марокко", "60401", "IAM"),
        new Region("dz", "Алжир", "60301", "Mobilis"),
        new Region("tn", "Тунис", "60502", "Tunisie Telecom"),
        new Region("ly", "Ливия", "60600", "Libyana"),
        new Region("ng", "Нигерия", "62130", "MTN NG"),
        new Region("za", "ЮАР", "65501", "Vodacom"),
        new Region("ke", "Кения", "63902", "Safaricom"),
        new Region("gh", "Гана", "62001", "MTN GH"),
        new Region("et", "Эфиопия", "63601", "Ethio Telecom"),
        new Region("tz", "Танзания", "64004", "Vodacom TZ"),
        new Region("ug", "Уганда", "64110", "MTN UG"),
        new Region("sn", "Сенегал", "60801", "Orange SN"),
        new Region("ci", "Кот-д'Ивуар", "61203", "Orange CI"),
        new Region("cm", "Камерун", "62401", "MTN CM"),
        new Region("ao", "Ангола", "63102", "Unitel"),
        new Region("mz", "Мозамбик", "64304", "Vodacom MZ"),
        new Region("zw", "Зимбабве", "64804", "Econet"),
        new Region("bw", "Ботсвана", "65201", "Mascom"),
        new Region("na", "Намибия", "64901", "MTC"),
        new Region("mu", "Маврикий", "61701", "my.t"),
        new Region("iq", "Ирак", "41820", "Zain IQ"),
        new Region("ir", "Иран", "43211", "MCI"),
        new Region("af", "Афганистан", "41220", "Roshan"),
        new Region("cy", "Кипр", "28001", "Cytamobile"),
        new Region("mt", "Мальта", "27801", "Epic"),
    };

    private static final Map<String, Region> BY_ISO;
    static {
        Map<String, Region> m = new LinkedHashMap<>();
        for (Region r : ALL) {
            m.put(r.iso, r);
        }
        BY_ISO = Collections.unmodifiableMap(m);
    }

    private RegionData() {}

    public static Region current() {
        String iso = Prefs.getRegionIso();
        Region r = BY_ISO.get(iso);
        return r != null ? r : ALL[0];
    }
}
