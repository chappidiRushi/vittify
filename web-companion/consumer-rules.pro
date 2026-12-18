# Keep kotlinx.serialization DTOs and Ktor/Netty reflection targets intact
-keepclassmembers class com.reddy.vittify.webcompanion.network.** { *; }
-keepclassmembers class com.reddy.vittify.webcompanion.contract.** { *; }
