package fr.familia.app.core.model

/*
 * Several people on one photo of « Qui est-ce ? » (30/12): its author marks the faces, the family
 * names each number. See docs/data-model.md, whoIsIt.
 */

/** A mark on a face, from 0 to 1 of the whole photo. Never moved once published. */
data class WhoIsItFace(val x: Double, val y: Double)

/**
 * What is said of a face: someone of the family or the tree ([personId]), or a free text. An empty
 * [name] is « Je ne connais pas ».
 */
data class WhoIsItName(val name: String, val personId: String? = null) {
    companion object {
        val Unknown = WhoIsItName("")
    }
}

/** The names one picks from: a household, or the relatives of the tree. */
data class WhoIsItPeople(val name: String, val people: List<WhoIsItName>)

/**
 * The family by household ([firstHouseholdId] first), then the relatives of the tree in a group
 * named [treeName]. Someone of the tree with the first name of another has their last name too.
 */
fun whoIsItPeople(family: Family, kin: List<Kin>, firstHouseholdId: String?, treeName: String): List<WhoIsItPeople> {
    val tree = GenealogyTree(family.members, kin, emptyList())
    val households = householdGroups(family)
        .sortedBy { it.household == null || it.household.id != firstHouseholdId }
        .map { group -> WhoIsItPeople(group.household?.name.orEmpty(), group.members.map { WhoIsItName(it.firstName, it.id) }) }
    val relatives = kin.map { WhoIsItName(tree.drawnName(it.id), it.id) }.sortedBy { it.name.lowercase() }
    return households + listOfNotNull(relatives.takeIf { it.isNotEmpty() }?.let { WhoIsItPeople(treeName, it) })
}

/** A name written by hand; when it is the one of a single person of [groups], it points to them. Null when blank. */
fun whoIsItTyped(text: String, groups: List<WhoIsItPeople>): WhoIsItName? {
    val name = text.replace(Regex("\\s+"), " ").trim().take(WhoIsItPost.MAX_WHO).trim()
    if (name.isEmpty()) return null
    val same = groups.flatMap { it.people }.filter { whoIsItPlain(it.name) == whoIsItPlain(name) }.distinctBy { it.personId }
    return same.singleOrNull() ?: WhoIsItName(name)
}

/** The names in one line, for the apps from before the faces: 80 characters at most, empty without any. */
fun whoIsItSummary(names: List<WhoIsItName>): String {
    val line = names.map { it.name }.filter { it.isNotBlank() }.joinToString(", ")
    return if (line.length <= WhoIsItPost.MAX_WHO) line else line.take(WhoIsItPost.MAX_WHO - 1).trimEnd(' ', ',') + "…"
}
