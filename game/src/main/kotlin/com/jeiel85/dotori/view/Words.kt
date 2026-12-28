package com.jeiel85.dotori.view

import com.jeiel85.dotori.core.Gear
import com.jeiel85.dotori.core.Goal
import com.jeiel85.dotori.core.Rider

/** Names and what things do, in Korean. */
object Words {
    val lands = listOf("숲바닥", "텃밭", "마을", "시내", "도시", "산과 바다", "우주")
    val things = listOf(
        "버섯", "솔방울", "조약돌", "깡통", "새집", "그루터기", "배추", "물뿌리개", "호박", "울타리", "손수레", "허수아비", "우체통", "벤치", "자전거", "가로등", "자동차", "집",
        "신호등", "분수", "버스", "전차", "시계탑", "극장", "급수탑", "광고판", "건물", "크레인", "관람차", "마천루", "돛단배", "등대", "다리", "성", "댐", "산봉우리", "인공위성", "로켓", "운석", "달", "토성", "태양")
    fun goal(g: Goal) = when (g) {
        Goal.CRUSH_40 -> "${g.need}개 부수기"; Goal.CRUSH_500 -> "한 번 달려 ${g.need}개 부수기"; Goal.LEAF_20 -> "은행잎 ${g.need}장 모으기"; Goal.LEAF_80 -> "한 번 달려 은행잎 ${g.need}장 모으기"
        Goal.CLEAN_3 -> "내리막에 딱 맞게 내리기 ${g.need}번"; Goal.CLEAN_10 -> "한 번 달려 딱 맞게 내리기 ${g.need}번"; Goal.STREAK_2, Goal.STREAK_6 -> "${g.need}번 내리 딱 맞게 내리기"
        Goal.ROW_10, Goal.ROW_25, Goal.ROW_50, Goal.ROW_100 -> "끊지 않고 ${g.need}개 부수기"; Goal.BLAZE_1 -> "불도토리 되기"; Goal.BLAZE_5, Goal.BLAZE_10 -> "한 번 달려 ${g.need}번 불붙기"
        Goal.LAND_1, Goal.LAND_2, Goal.LAND_3, Goal.LAND_4, Goal.LAND_5, Goal.LAND_6 -> "'${lands[g.need]}'까지 굴러가기"; Goal.RIDER_3 -> "친구 ${g.need}마리 태우기"; Goal.FULL_3 -> "친구 ${g.need}마리를 한꺼번에 태우기"; Goal.MET_9 -> "친구 ${g.need}마리 모두 만나기"
        Goal.TOP_1 -> "그 땅에서 가장 큰 것 부수기"; Goal.TOP_15 -> "그 땅에서 가장 큰 것 ${g.need}개 부수기"; Goal.SAFE_2 -> "안 부딪고 다음 땅으로 가기 ${g.need}번"; Goal.SAFE_3 -> "한 번 달려 안 부딪고 ${g.need}번 넘어가기"
        Goal.KINDS_24 -> "서로 다른 것 ${g.need}가지 부수기"; Goal.KINDS_42 -> "${g.need}가지 모두 부수기"
    }
    fun name(r: Rider) = when (r) { Rider.OWL -> "올빼미"; Rider.BOAR -> "멧돼지"; Rider.FROG -> "개구리"; Rider.HEDGEHOG -> "고슴도치"; Rider.RABBIT -> "토끼"; Rider.BEAVER -> "비버"; Rider.SWALLOW -> "제비"; Rider.BEAR -> "곰"; Rider.FOX -> "여우" }
    fun effect(r: Rider) = when (r) {
        Rider.OWL -> "은행잎을 끌어와요"; Rider.BOAR -> "더 큰 것도 부숴요"; Rider.FROG -> "잘못 내려도 안 느려져요"; Rider.HEDGEHOG -> "부딪혀도 안 작아져요"; Rider.RABBIT -> "딱 맞게 내리면 더 빨라요"
        Rider.BEAVER -> "도토리가 빨리 커져요"; Rider.SWALLOW -> "천천히 내려와요"; Rider.BEAR -> "세게 내리면 둘레를 부숴요"; Rider.FOX -> "불이 빨리 붙어요"
    }
    fun name(g: Gear) = when (g) { Gear.HEADSTART -> "굵은 도토리"; Gear.COAT -> "털목도리"; Gear.WINGS -> "나뭇잎 망토"; Gear.EMBER -> "불씨"; Gear.BASKET -> "바구니" }
    fun effect(g: Gear, l: Int) = when (g) { Gear.HEADSTART -> "시작할 때 ${8 * l}% 커요"; Gear.COAT -> "겨울이 ${3 * l}걸음 늦게 와요"; Gear.WINGS -> "${6 * l}% 천천히 떨어져요"; Gear.EMBER -> "불이 ${"%.1f".format(.6f * l)}초 더 타요"; Gear.BASKET -> "${15 * l}%로 은행잎이 둘" }
    fun picture(g: Gear) = "gear${g.ordinal}"
    /** A size as people say it, from millimetres. */
    fun size(mm: Long): String = when {
        mm < 1000 -> "${mm / 10} cm"; mm < 10_000 -> "%.2f m".format(java.util.Locale.ROOT, mm / 1000.0); mm < 100_000 -> "%.1f m".format(java.util.Locale.ROOT, mm / 1000.0); mm < 1_000_000 -> "${mm / 1000} m"
        mm < 100_000_000 -> "%.1f km".format(java.util.Locale.ROOT, mm / 1e6); else -> "%,d km".format(java.util.Locale.ROOT, mm / 1_000_000)
    }
}
