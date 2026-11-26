param(
    [string]$SourceFile,
    [string]$OutputPath = (Join-Path $PSScriptRoot '..\app\src\main\assets\mapa_carmen.json')
)

# Development only: the installed application reads the generated asset.
$ErrorActionPreference = 'Stop'
$bbox = '18.61,-91.88,18.69,-91.74'
$classes = 'motorway','trunk','primary','secondary','tertiary','unclassified','residential',
    'living_street','service','pedestrian','footway','path','steps','track','cycleway','trunk_link',
    'primary_link','secondary_link','tertiary_link'
$restricted = 'no','private','customers','permit','use_sidepath'
if ($SourceFile) {
    $data = [IO.File]::ReadAllText((Resolve-Path $SourceFile).Path) | ConvertFrom-Json
} else {
    $query = "[out:json][timeout:45];way[highway]($bbox)->.roads;" +
        "(.roads;way[natural=coastline]($bbox);way[natural=water]($bbox););out geom;node(w.roads)[barrier];out body;"
    $url = 'https://overpass-api.de/api/interpreter?data=' + [uri]::EscapeDataString($query)
    $data = (Invoke-WebRequest -UseBasicParsing -Uri $url -UserAgent 'CarmenAR Academic Mapping Project/1.0' `
        -TimeoutSec 55).Content | ConvertFrom-Json
}
if ($data.remark -or -not $data.elements) { throw 'Incomplete OpenStreetMap response' }

function Get-FootDirection($tags) {
    if ($tags.foot -in $restricted -or $tags.area -eq 'yes' -or $tags.motorroad -eq 'yes' -or
        $tags.highway -eq 'motorway' -or ((-not $tags.foot -or $tags.foot -eq 'unknown') -and
        ($tags.access -in $restricted -or $tags.highway -in @('trunk','trunk_link','cycleway')))) { return 2 }
    $forward = $tags.'oneway:foot' -ne '-1' -and $tags.'foot:forward' -notin $restricted
    $backward = $tags.'oneway:foot' -notin @('yes','1','true') -and $tags.'foot:backward' -notin $restricted
    if ($forward -and $backward) { return 0 }
    if ($forward) { return 1 }
    if ($backward) { return -1 }
    return 2
}

$roads = [Collections.Generic.List[object]]::new()
$coast = [Collections.Generic.List[object]]::new()
$water = [Collections.Generic.List[object]]::new()
$barriers = [Collections.Generic.List[long]]::new()
$routable = 0
foreach ($element in $data.elements) {
    $tags = $element.tags
    if ($element.type -eq 'node' -and $tags.barrier) {
        if ($tags.foot -in $restricted -or (-not $tags.foot -and ($tags.access -in $restricted -or
            $tags.barrier -in @('wall','fence','block','chain','gate','lift_gate')))) {
            $barriers.Add([long]$element.id)
        }
        continue
    }
    if ($element.type -ne 'way' -or $element.geometry.Count -lt 2 -or
        ($tags.highway -notin $classes -and $tags.natural -notin @('coastline','water'))) { continue }
    if ($element.nodes.Count -ne $element.geometry.Count -or $element.geometry -contains $null) {
        throw "Incomplete geometry for OSM way $($element.id)"
    }
    $points = [Collections.Generic.List[object]]::new()
    foreach ($point in $element.geometry) { $points.Add(@([double]$point.lat, [double]$point.lon)) }
    if ($tags.highway -in $classes) {
        $direction = Get-FootDirection $tags
        $roads.Add([ordered]@{ c=$tags.highway; p=$points; n=$element.nodes; nombre=[string]$tags.name; pie=$direction })
        if ($direction -ne 2) { $routable++ }
    } elseif ($tags.natural -eq 'coastline') {
        $coast.Add($points)
    } elseif ($tags.natural -eq 'water' -and $points.Count -ge 4 -and $element.nodes[0] -eq $element.nodes[-1]) {
        $water.Add($points)
    }
}
if ($routable -lt 1000 -or $coast.Count -eq 0) { throw 'Incomplete street or coastline extract' }

$map = [ordered]@{
    meta = [ordered]@{
        fuente = 'OpenStreetMap via Overpass'
        atribucion = ([char]0x00A9) + ' OpenStreetMap contributors'
        licencia = 'ODbL 1.0 (https://www.openstreetmap.org/copyright)'
        fecha = ([string]$data.osm3s.timestamp_osm_base).Split('T')[0]
        centro = @(18.65, -91.82)
        bbox = @(18.61, -91.88, 18.69, -91.74)
        nota = 'Extracto de Ciudad del Carmen con topologia peatonal.'
    }
    calles = $roads
    costa = $coast
    agua = $water
    barreras = $barriers
}
$json = ConvertTo-Json -InputObject $map -Depth 10 -Compress
[IO.File]::WriteAllText($OutputPath, $json + "`n", [Text.UTF8Encoding]::new($false))
Write-Host "$($roads.Count) streets ($routable routable), $($coast.Count) coastlines, $($water.Count) water polygons"
