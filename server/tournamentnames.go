package main

import "strconv"

var tourNames = []string{
	"Saetando", "Xolos", "Heñirás", "Oleáceas",
	"Airaste", "Códex", "Hedíamos", "Aroideas",
	"Ludiremos", "Zotes", "Laxaría", "Ecuórea",
	"Oteaban", "Ñames", "Zapó", "Opiáceos",
	"Helearon", "Quid", "Fugaron", "Saduceo",
	"Leudamos", "Jade", "Mugirán", "Tehuanas",
	"Sumiesen", "Axones", "Hipaban", "Oteador",
	"Datábamos", "Zetas", "Vejarás", "Aerobio",
}

var romanRounds = []string{"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"}

func tourName(n int) string {
	round := n / len(tourNames)
	suffix := " " + strconv.Itoa(round+1)
	if round < len(romanRounds) {
		suffix = romanRounds[round]
	}
	return tourNames[n%len(tourNames)] + suffix
}

func testTourName(n int) string {
	return "Prueba " + strconv.Itoa(n+1)
}
