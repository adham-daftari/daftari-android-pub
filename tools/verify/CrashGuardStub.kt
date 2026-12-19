// Test double: PrefsDump بينادي CrashGuard.log بس جوّه catch — مش مسار التست.
package com.daftari.app
object CrashGuard { fun log(t: Throwable) { println("[stub CrashGuard.log] ${t.javaClass.simpleName}") } }
