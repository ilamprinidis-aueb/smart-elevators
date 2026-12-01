package ui.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Assert;
import org.junit.Test;

public class TestUiDtos {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    public void testRideRequestSerialization() throws Exception {
        RideRequestDto request = new RideRequestDto(2, 7);
        String json = mapper.writeValueAsString(request);
        RideRequestDto parsed = mapper.readValue(json, RideRequestDto.class);

        Assert.assertEquals(2, parsed.sourceFloor());
        Assert.assertEquals(7, parsed.destinationFloor());
    }

    @Test
    public void testRideResponseIgnoresUnknownFields() throws Exception {
        String json = "{\"status\":200,\"assignedElevator\":\"B\",\"extraField\":\"ignored\"}";
        RideResponseDto parsed = mapper.readValue(json, RideResponseDto.class);

        Assert.assertEquals(200, parsed.status());
        Assert.assertEquals("B", parsed.assignedElevator());
    }

    @Test
    public void testFloorMessageHandlesTextAndNull() throws Exception {
        FloorMessageDto alert = mapper.readValue("{\"message\":\"Fire alarm\"}", FloorMessageDto.class);
        FloorMessageDto reset = mapper.readValue("{\"message\":null}", FloorMessageDto.class);

        Assert.assertEquals("Fire alarm", alert.message());
        Assert.assertNull(reset.message());
    }

    @Test
    public void testStatusResponseSerialization() throws Exception {
        String json = mapper.writeValueAsString(new StatusResponseDto(200));
        Assert.assertEquals("{\"status\":200}", json);
    }
}