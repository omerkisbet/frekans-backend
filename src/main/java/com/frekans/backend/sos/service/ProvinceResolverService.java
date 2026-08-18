package com.frekans.backend.sos.service;

import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.io.ParseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.geojson.GeoJsonReader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
//imports

@Service
public class ProvinceResolverService {
    private record ProvinceBoundary(
            Short code,
            String name,
            Geometry geometry
    ) {//api for Provinces
    }
    private final List<ProvinceBoundary> provinces =new ArrayList<>();//field 1

    public ProvinceResolverService(ObjectMapper objectMapper) throws IOException, ParseException {
        ClassPathResource resource =
                new ClassPathResource("static/maps/turkey-provinces.geojson");//it takes turkey map as a file
        try (InputStream inputStream = resource.getInputStream()) {
            JsonNode root =objectMapper.readTree(inputStream);
            JsonNode features =root.path("features");
            GeoJsonReader geoJsonReader =new GeoJsonReader();
            for (JsonNode feature: features){
                JsonNode properties =feature.path("properties");
                JsonNode geometryNode =feature.path("geometry");
                String adminLevel =properties.path("admin_level").asText();
                if (!"4".equals(adminLevel)){
                    continue;
                }
                String geometryType = geometryNode.path("type").asText();
                if (
                        !"Polygon".equals(geometryType) &&!"MultiPolygon".equals(geometryType)
                ) {
                    continue;
                }
                String provinceName =properties.path("name:tr").asText();
                if (provinceName.isBlank()) {
                    provinceName =properties.path("name").asText();
                }
                String isoCode =properties.path("ISO3166-2").asText();
                if( isoCode.startsWith("TR-")){
                    String codePart= isoCode.substring(3);
                    Short provinceCode= Short.parseShort(codePart);
                    if (provinceCode <1||provinceCode >81) {
                        continue;
                    }

                    String geometryJson =objectMapper.writeValueAsString(geometryNode);
                    Geometry geometry =geoJsonReader.read(geometryJson);
                    provinces.add(
                            new ProvinceBoundary(provinceCode, provinceName, geometry
                            )
                    );
                }







            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Türkiye il sınırları GeoJSON dosyası yüklenemedi.",exception
            );
        }


    }
    private final GeometryFactory geometryFactory = new GeometryFactory();
    public Short resolveProvinceCode(double latitude, double longitude){

        Coordinate coordinate =new Coordinate(longitude,latitude);
        Point point =geometryFactory.createPoint(coordinate);
        for (ProvinceBoundary province: provinces){

            if (province.geometry().covers(point)) {
                return province.code();
            }
        }
        return null;



    }




}
