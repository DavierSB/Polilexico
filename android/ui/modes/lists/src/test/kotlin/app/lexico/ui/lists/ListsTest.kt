package app.lexico.ui.lists

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ListsTest {
  private val lexicon = Lexicon.parse(
    listOf("v\t900\t999\trecazar:id\tcazar recazar", "n\t500\t500\tm, mp\thoz hoces", "n\t0\t-1\tm\tcheque"),
    { listOf("v\t999\t0\tcaza", "n\t750\t1\thoz", "n\t500\t1\thoces", "v\t250\t0\tcazar", "n\t-1\t2\tCeque") },
    { listOf("1casar 5cozar", "", "") },
  )

  @Test
  fun parsesDigraphsAsOneTile() {
    assertEquals("Ceque", WordKeys.parse("cheque"))
    assertEquals("ch", WordKeys.parse("c h").let(WordKeys::show))
    assertEquals(listOf("CH", "E"), WordKeys.tiles("Ce"))
    assertEquals("Ce", WordKeys.of(listOf("CH", "E")))
  }

  @Test
  fun simpleLettersExcludeDigraphsAndRareLetters() {
    val simple = Filter(simpleOnly = true)
    assertTrue(simple.matches("cazar".replace('z', 's')))
    assertFalse(simple.matches("cazar"))
    assertFalse(simple.matches("Ceque"))
  }

  @Test
  fun familyPassesWhenOneWordMatches() {
    assertEquals(listOf("v:cazar"), lexicon.filter(FilterSpec(maxLength = 4, kind = Kind.VERBAL)).map { it.key })
    assertEquals(emptyList<String>(), lexicon.filter(FilterSpec(minLength = 5, kind = Kind.VERBAL)).map { it.key })
  }

  @Test
  fun familyNeedsOneFormMeetingTheWholeFilter() {
    val q = Lexicon.parse(
      listOf("v\t9\t9\t\tlamber lambisquear", "v\t9\t9\t\tjaquir", "v\t9\t9\t\tquejar"),
      { listOf("v\t9\t0\tlame", "v\t9\t0\tlamber", "v\t9\t0\tlambisque", "v\t9\t1\tjaquir", "v\t9\t2\tqueja", "v\t9\t2\tquejar") },
    )
    assertEquals(listOf("v:quejar"), q.filter(FilterSpec(minLength = 4, maxLength = 5, contains = "q")).map { it.key })
    assertEquals(listOf("v:lamber", "v:jaquir", "v:quejar"), q.filter(FilterSpec(minLength = 4, maxLength = 9, contains = "q")).map { it.key })
  }

  @Test
  fun placedWordReachesItsFamilies() {
    assertEquals(setOf("w:caza", "v:cazar"), lexicon.unitsOf("caza").map { it.key }.toSet())
    assertEquals("caza", lexicon.find("w:caza")?.head)
  }

  @Test
  fun specSurvivesEncoding() {
    val spec = FilterSpec(3, 7, "aerch", "c..", "..s", Kind.VERBAL, Order.LENGTH, 2, null, simpleOnly = true, words = true, start = "ch", end = "ar")
    assertEquals(spec, FilterSpec.decode(spec.encode()))
    assertNull(FilterSpec.decode("roto"))
  }

  @Test
  fun oldSpecsDecodeWithoutStartOrEnd() {
    assertEquals(FilterSpec(contains = "aa"), FilterSpec.decode("2|10|aa|||ALL|POINTS||||f"))
  }

  @Test
  fun startAndEndFixTheEdges() {
    val chAr = FilterSpec(start = "ch", end = "ar").filter()
    assertTrue(chAr.matches("Car"))
    assertFalse(chAr.matches("cazar"))
    assertEquals(listOf("Empieza por CH", "Termina en AR"), FilterSpec(start = "ch", end = "ar").summary())
  }

  @Test
  fun listCountsOnlyItsMembers() {
    val list = WordList("x", "Mi lista", 1L, FilterSpec(), listOf("v:cazar", "n:hoz")).learn(listOf("v:cazar", "w:caza"))
    assertEquals(50, list.percent)
    assertEquals(listOf("n:hoz"), list.pending)
    assertEquals(list, WordList.decode("x", list.encode()))
  }

  @Test
  fun inProgressNeedsALearnedWordAndRecentUseWhenBarelyStarted() {
    val members = (1..40).map { "n:w$it" }
    val day = 24 * 60 * 60 * 1000L
    val fresh = WordList("x", "Mi lista", 1L, FilterSpec(), members, studied = 5)
    assertFalse(fresh.inProgress(0L))
    val barely = fresh.learn(listOf("n:w1")).copy(used = 10 * day)
    assertTrue(barely.inProgress(12 * day))
    assertFalse(barely.inProgress(14 * day))
    assertTrue(barely.learn(listOf("n:w2")).inProgress(14 * day))
    assertEquals(barely, WordList.decode("x", barely.encode()))
  }

  @Test
  fun completingAListCountsEachTime() {
    val list = WordList("x", "Mi lista", 1L, FilterSpec(), listOf("v:cazar", "n:hoz")).learn(listOf("v:cazar"))
    assertTrue(list.inProgress(0L))
    val done = list.learn(listOf("n:hoz")).learn(listOf("n:hoz"))
    assertEquals(1, done.completions)
    assertEquals(2, done.restart().learn(listOf("v:cazar", "n:hoz")).completions)
    assertEquals(done, WordList.decode("x", done.encode()))
    assertEquals(1, CompletedStudies(listOf(done, list)).studies)
    assertEquals(2, CompletedStudies(listOf(done, list)).families)
  }

  @Test
  fun handsFavourImportantForms() {
    val forms = lexicon.forms(lexicon.find("v:cazar")!!)
    val picks = (1..2000).map { Hands.form(forms, Filter(), Random(it)) }.groupingBy { it }.eachCount()
    assertTrue(picks.getValue("caza") > picks.getValue("cazar"))
    assertEquals("cazar", Hands.form(forms, Filter(minLength = 5)))
  }

  @Test
  fun similarWordsCarryTheirRule() {
    assertEquals(listOf(Similar("casar", Likeness.SOUND), Similar("cozar", Likeness.VOWEL)), lexicon.similar(lexicon.find("v:cazar")!!))
    assertEquals(lexicon.similar(lexicon.find("v:cazar")!!), lexicon.similar(lexicon.find("w:caza")!!))
  }

  @Test
  fun verbTraitsBelongToEachVerb() {
    val cazar = lexicon.find("v:cazar")!!
    assertEquals(emptyList<VerbTrait>(), cazar.traits("cazar"))
    assertEquals(listOf(VerbTrait.INTRANSITIVE, VerbTrait.DEFECTIVE), cazar.traits("recazar"))
  }

  @Test
  fun wordsShowTheirTag() {
    val tagged = Lexicon.parse(
      listOf("v\t9\t9\tcaer:i\tcaer", "v\t0\t0\tamatar:x\tamatar", "n\t5\t5\tm\tazucar", "n\t5\t5\tm\tmilitar", "v\t5\t5\t\tmilitar"),
      { listOf("v\t0\t1\tamatar", "n\t5\t2\tazucar", "n\t5\t2\tazucares", "v\t9\t0\tcaer", "b\t5\t3,4\tmilitar") },
    )
    assertEquals(listOf("intr.", "desus.", "NoVerbo", null, null), listOf("caer", "amatar", "azucar", "militar", "azucares").map(tagged::tag))
  }

  @Test
  fun defaultListsKeepTheirProgress() {
    val lines = listOf(
      "Verbos/Letra Z\tLetra Z, letras simples · 5 letras\t2|10|z|||VERBAL|POINTS||||f\tJefe de familia de 5 letras\tv:cazar",
      "NoVerbos\t\t2|10||||ALL|POINTS||||f\t\t",
    )
    val first = ListCatalog.parse(lines, emptyList())
    val list = (first.entries(listOf("Verbos", "Letra Z")).single() as CatalogEntry.Leaf).list
    val again = ListCatalog.parse(lines, listOf(list.learn(listOf("v:cazar"))))
    assertEquals(listOf("Verbos", "NoVerbos"), again.entries(emptyList()).map { (it as CatalogEntry.Sub).folder.name })
    assertEquals(100, again.find(list.id)!!.percent)
    assertTrue(list.isDefault)
  }

  @Test
  fun repeatedLetterReadsOnce() {
    assertEquals(listOf("Con la letra D duplicada"), FilterSpec(contains = "dd").summary())
  }

  @Test
  fun restOfLettersCanBeSimple() {
    val qAndSimple = Filter(contains = "q", simpleOnly = true)
    assertTrue(qAndSimple.matches("queso"))
    assertFalse(qAndSimple.matches("quemar"))
  }

  @Test
  fun filterPositionsBecomeRequiredFixedTiles() {
    val filter = Filter(fixed = mapOf(1 to 'a'), fixedEnd = mapOf(1 to 'f'), start = "", end = "s")
    assertEquals(setOf(1, 4, 5), filter.requiredFixed(6))
    assertEquals(setOf(0, 1), Filter(start = "ca").requiredFixed(5))
    assertEquals(emptySet<Int>(), Filter(start = "casa").requiredFixed(4))
  }
}
