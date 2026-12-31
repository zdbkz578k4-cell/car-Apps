// The film's shots: several processes at once, with room for big pictures, and no "su" of this machine for the phone to find. For this machine only.
allprojects { tasks.withType<Test>().configureEach { maxParallelForks = 4; maxHeapSize = "2g"; environment("PATH", "/nonexistent"); outputs.upToDateWhen { false } } }
