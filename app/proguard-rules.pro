# 15-дәріс: Gson рефлексиямен оқитын DTO және Room Entity кластарын R8-ден қорғау
-keep class kz.mybudget.data.remote.dto.** { *; }
-keep class kz.mybudget.data.local.entity.** { *; }
-keepclassmembers enum kz.mybudget.domain.model.** { *; }
