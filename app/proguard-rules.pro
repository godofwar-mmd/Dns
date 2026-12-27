# keep only what Android must find by name
-keep class ir.gamedns.MainActivity { <init>(); }
-keep class ir.gamedns.DnsVpnService { <init>(); }

# obfuscate as hard as R8 allows
-repackageclasses ''
-allowaccessmodification
-overloadaggressively
-optimizationpasses 5

# move every URL and server address out of source into one array, XORed,
# decoded only at the moment it is used
